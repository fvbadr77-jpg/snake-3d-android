"""Google Play one-time purchase verifier. Run behind HTTPS and rate limiting."""
import json
import os
from urllib.parse import quote

PACKAGE = "com.NokiaOld.snake"
PRODUCTS = {"snake_ai_pro", "snake_ai_premium", "snake_ai_ultra"}
BASE = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"


def eligible(purchase, product, allow_test=False):
    return (
        purchase.get("purchaseState") == 0
        and purchase.get("consumptionState", 0) == 0
        and purchase.get("productId", product) == product
        and (allow_test or "purchaseType" not in purchase)
    )


def verify(product, token):
    import google.auth
    from google.auth.transport.requests import AuthorizedSession

    credentials, _ = google.auth.default(
        scopes=["https://www.googleapis.com/auth/androidpublisher"]
    )
    with AuthorizedSession(credentials) as session:
        url = f"{BASE}/{PACKAGE}/purchases/products/{product}/tokens/{quote(token, safe='')}"
        response = session.get(url, timeout=15)
        if response.status_code == 404:
            return False
        response.raise_for_status()
        purchase = response.json()
        if not eligible(purchase, product, os.getenv("SNAKE_ALLOW_TEST_PURCHASES") == "1"):
            return False
        if purchase.get("acknowledgementState", 0) == 0:
            ack = session.post(url + ":acknowledge", json={}, timeout=15)
            if not ack.ok:
                # Another request may have acknowledged the same purchase.
                check = session.get(url, timeout=15)
                check.raise_for_status()
                if check.json().get("acknowledgementState") != 1:
                    ack.raise_for_status()
        return True


def application(environ, start_response):
    def reply(status, data):
        body = json.dumps(data).encode("utf-8")
        start_response(status, [("Content-Type", "application/json"),
                                ("Cache-Control", "no-store"),
                                ("Content-Length", str(len(body)))])
        return [body]

    if environ.get("REQUEST_METHOD") != "POST" or environ.get("PATH_INFO") != "/verify":
        return reply("404 Not Found", {"verified": False})
    try:
        size = int(environ.get("CONTENT_LENGTH") or "0")
        if not 0 < size <= 8192:
            return reply("400 Bad Request", {"verified": False})
        data = json.loads(environ["wsgi.input"].read(size))
        product, token = data.get("productId"), data.get("purchaseToken")
        if product not in PRODUCTS or not isinstance(token, str) or not 1 <= len(token) <= 4096:
            return reply("400 Bad Request", {"verified": False})
    except (ValueError, TypeError, AttributeError):
        return reply("400 Bad Request", {"verified": False})
    try:
        if not verify(product, token):
            return reply("403 Forbidden", {"verified": False})
        return reply("200 OK", {"verified": True})
    except Exception:
        # Never log purchase tokens or credentials.
        return reply("503 Service Unavailable", {"verified": False})
