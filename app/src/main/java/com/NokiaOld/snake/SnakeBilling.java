package com.NokiaOld.snake;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import com.android.billingclient.api.*;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

/** Google Play handles checkout and non-consumable purchase restoration. */
final class SnakeBilling implements PurchasesUpdatedListener {
    interface Listener { void billingChanged(String message); }
    private final Activity activity;
    private final SnakeEntitlements access;
    private final BillingClient client;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Map<String, ProductDetails> products = new HashMap<>();
    private Listener listener;
    private boolean closed, connecting;
    SnakeBilling(Activity activity, SnakeEntitlements access) {
        this.activity = activity; this.access = access;
        client = BillingClient.newBuilder(activity)
                .setListener(this)
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection().build();
    }
    void listen(Listener l) { listener = l; }
    private boolean hasServer() { return !BuildConfig.SNAKE_VERIFICATION_URL.isEmpty(); }
    private void notifyUi(String message) {
        main.post(() -> { if (!closed && listener != null) listener.billingChanged(message); });
    }
    void connect() {
        if (closed) return;
        if (client.isReady()) { refresh(); return; }
        if (connecting) return;
        connecting = true;
        client.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult result) {
                connecting = false;
                if (closed) return;
                if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) refresh();
                else notifyUi("Google Play Billing is unavailable.");
            }
            @Override public void onBillingServiceDisconnected() {
                connecting = false;
                if (!closed) notifyUi("Google Play Billing disconnected.");
            }
        });
    }
    private void refresh() {
        List<QueryProductDetailsParams.Product> list = new ArrayList<>();
        for (String id : SnakeEntitlements.PRODUCTS) list.add(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id).setProductType(BillingClient.ProductType.INAPP).build());
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(list).build(),
                (result, details) -> main.post(() -> {
                    if (closed) return;
                    products.clear();
                    if (result.getResponseCode() == BillingClient.BillingResponseCode.OK)
                        for (ProductDetails p : details.getProductDetailsList()) products.put(p.getProductId(), p);
                    notifyUi(products.isEmpty() ? "Play products are not available for this account." : "");
                }));
        restore();
    }
    void restore() {
        if (!client.isReady()) { connect(); return; }
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP).build(), (result, purchases) -> {
            if (closed) return;
            if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) verifyOwned(purchases);
            else notifyUi("Could not restore Google Play purchases.");
        });
    }
    private ProductDetails.OneTimePurchaseOfferDetails buyOffer(ProductDetails product) {
        if (product == null) return null;
        List<ProductDetails.OneTimePurchaseOfferDetails> offers = product.getOneTimePurchaseOfferDetailsList();
        ProductDetails.OneTimePurchaseOfferDetails fallback = null;
        if (offers != null) for (ProductDetails.OneTimePurchaseOfferDetails offer : offers) {
            if (offer.getRentalDetails() != null || offer.getPreorderDetails() != null) continue;
            if (offer.getOfferId() == null) return offer;
            if (fallback == null) fallback = offer;
        }
        return fallback != null ? fallback : product.getOneTimePurchaseOfferDetails();
    }
    String price(int tier) {
        ProductDetails.OneTimePurchaseOfferDetails offer = buyOffer(products.get(SnakeEntitlements.PRODUCTS[tier - 1]));
        return offer == null ? null : offer.getFormattedPrice();
    }
    void buy(int tier) {
        ProductDetails p = products.get(SnakeEntitlements.PRODUCTS[tier - 1]);
        ProductDetails.OneTimePurchaseOfferDetails offer = buyOffer(p);
        if (!client.isReady() || offer == null) {
            notifyUi("Google Play product unavailable. Try restoring purchases."); connect(); return;
        }
        BillingFlowParams.ProductDetailsParams.Builder item = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(p);
        if (offer.getOfferToken() != null) item.setOfferToken(offer.getOfferToken());
        BillingResult result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(java.util.Collections.singletonList(item.build())).build());
        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK)
            notifyUi("Could not open Google Play checkout.");
    }
    @Override public void onPurchasesUpdated(BillingResult result, List<Purchase> purchases) {
        if (closed) return;
        if (result.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase p : purchases) if (p.getPurchaseState() == Purchase.PurchaseState.PENDING)
                notifyUi("Payment pending. Access opens after confirmation.");
            restore();
        } else if (result.getResponseCode() != BillingClient.BillingResponseCode.USER_CANCELED)
            notifyUi("Purchase could not be completed.");
    }
    private void verifyOwned(List<Purchase> purchases) {
        if (!hasServer()) {
            main.post(() -> processPlayOwned(purchases));
            return;
        }
        worker.execute(() -> {
            int highest = 0;
            try {
                for (Purchase p : purchases) {
                    if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED) continue;
                    for (String id : p.getProducts()) {
                        int tier = SnakeEntitlements.productTier(id);
                        if (tier > 0 && verify(id, p.getPurchaseToken())) highest = Math.max(highest, tier);
                    }
                }
                final int verified = highest;
                main.post(() -> {
                    if (closed) return;
                    access.setVerifiedPaidTier(verified);
                    notifyUi(verified > 0 ? "Google Play access verified." : "");
                });
            } catch (Exception e) {
                notifyUi("Verification unavailable. Existing access was kept; try Restore.");
            }
        });
    }
    private boolean validPlaySignature(Purchase purchase) {
        String key = BuildConfig.SNAKE_PLAY_LICENSE_KEY;
        if (key.isEmpty()) return true; // Purchase came directly from BillingClient.
        try {
            byte[] bytes = android.util.Base64.decode(key, android.util.Base64.DEFAULT);
            java.security.PublicKey publicKey = java.security.KeyFactory.getInstance("RSA")
                    .generatePublic(new java.security.spec.X509EncodedKeySpec(bytes));
            java.security.Signature signature = java.security.Signature.getInstance("SHA1withRSA");
            signature.initVerify(publicKey);
            signature.update(purchase.getOriginalJson().getBytes(StandardCharsets.UTF_8));
            return signature.verify(android.util.Base64.decode(purchase.getSignature(), android.util.Base64.DEFAULT));
        } catch (Exception e) { return false; }
    }
    private void processPlayOwned(List<Purchase> purchases) {
        if (closed) return;
        int highest = 0;
        List<Purchase> acknowledge = new ArrayList<>();
        java.util.HashSet<String> tokens = new java.util.HashSet<>();
        for (Purchase p : purchases) {
            if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED || !validPlaySignature(p)) continue;
            boolean recognized = false;
            for (String id : p.getProducts()) {
                int tier = SnakeEntitlements.productTier(id);
                if (tier > 0) { highest = Math.max(highest, tier); recognized = true; }
            }
            if (recognized && !p.isAcknowledged() && tokens.add(p.getPurchaseToken())) acknowledge.add(p);
        }
        final int tier = highest;
        if (acknowledge.isEmpty()) { finishPlaySync(tier); return; }
        final int[] remaining = {acknowledge.size()};
        final boolean[] failed = {false};
        for (Purchase p : acknowledge) {
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(p.getPurchaseToken()).build(), result -> main.post(() -> {
                        if (closed) return;
                        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) failed[0] = true;
                        if (--remaining[0] == 0) {
                            if (failed[0]) notifyUi("Purchase acknowledgment failed. Try Restore again.");
                            else finishPlaySync(tier);
                        }
                    }));
        }
    }
    private void finishPlaySync(int tier) {
        access.setVerifiedPaidTier(tier);
        notifyUi(tier > 0 ? "Google Play access restored." : "");
    }
    private boolean verify(String product, String token) throws Exception {
        URL url = new URL(BuildConfig.SNAKE_VERIFICATION_URL);
        if (!"https".equalsIgnoreCase(url.getProtocol())) throw new IllegalStateException();
        HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
        c.setInstanceFollowRedirects(false);
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setConnectTimeout(12000); c.setReadTimeout(20000);
        c.setRequestProperty("Content-Type", "application/json");
        byte[] data = new JSONObject().put("productId", product).put("purchaseToken", token)
                .toString().getBytes(StandardCharsets.UTF_8);
        try {
            try (OutputStream out = c.getOutputStream()) { out.write(data); }
            int status = c.getResponseCode();
            if (status == 403 || status == 404) return false;
            if (status != 200) throw new IllegalStateException();
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[1024]; int n;
                while ((n = in.read(buf)) != -1) {
                    if (out.size() + n > 4096) throw new IllegalStateException();
                    out.write(buf, 0, n);
                }
                return new JSONObject(out.toString("UTF-8")).optBoolean("verified", false);
            }
        } finally { c.disconnect(); }
    }
    void close() {
        closed = true; listener = null;
        client.endConnection(); worker.shutdownNow();
    }
}
