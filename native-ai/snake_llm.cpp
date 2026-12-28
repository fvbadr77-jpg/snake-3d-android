#include <jni.h>
#include "llama.h"
#include <algorithm>
#include <atomic>
#include <mutex>
#include <string>
#include <vector>

namespace {
std::mutex model_mutex;
std::atomic<bool> canceled{false};
llama_model * model = nullptr;
std::string model_path;
bool backend_ready = false;

void release_model() {
    if (model) llama_model_free(model);
    model = nullptr;
    model_path.clear();
}

bool load_model(const std::string & path) {
    if (model && model_path == path) return true;
    release_model();
    if (!backend_ready) { llama_backend_init(); backend_ready = true; }
    auto params = llama_model_default_params();
    params.n_gpu_layers = 0;
    model = llama_model_load_from_file(path.c_str(), params);
    if (!model) return false;
    model_path = path;
    return true;
}

bool batch_tokens(llama_batch_ext * batch, const llama_token * tokens, int count, int pos) {
    llama_batch_ext_clear(batch);
    for (int i = 0; i < count; ++i) {
        int index = llama_batch_ext_add_token(batch, 0, tokens[i]);
        if (index < 0) return false;
        llama_pos p = pos + i;
        llama_batch_ext_set_pos(batch, index, &p);
    }
    llama_batch_ext_set_output_logits(batch, count - 1, true);
    return true;
}
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_NokiaOld_snake_SnakeLocalModel_nativeGenerate(JNIEnv * env, jclass, jstring path, jbyteArray prompt) try {
    std::lock_guard<std::mutex> lock(model_mutex);
    canceled.store(false);
    const char * chars = env->GetStringUTFChars(path, nullptr);
    if (!chars) return nullptr;
    std::string filename(chars);
    env->ReleaseStringUTFChars(path, chars);
    if (!load_model(filename)) return nullptr;
    jsize length = env->GetArrayLength(prompt);
    if (length <= 0 || length > 16000) return nullptr;
    std::vector<jbyte> bytes(length);
    env->GetByteArrayRegion(prompt, 0, length, bytes.data());
    const auto * vocab = llama_model_get_vocab(model);
    const char * text = reinterpret_cast<const char *>(bytes.data());
    int count = -llama_tokenize(vocab, text, length, nullptr, 0, true, true);
    constexpr int context_size = 2048;
    constexpr int max_new = 128;
    if (count < 1 || count > context_size - max_new - 8) return nullptr;
    std::vector<llama_token> tokens(count);
    if (llama_tokenize(vocab, text, length, tokens.data(), count, true, true) < 0) return nullptr;

    auto params = llama_context_default_params();
    params.n_ctx = context_size;
    params.n_batch = 256;
    params.n_ubatch = 128;
    params.n_threads = 4;
    params.n_threads_batch = 4;
    auto * ctx = llama_init_from_model(model, params);
    if (!ctx) return nullptr;
    auto * batch = llama_batch_ext_init(ctx);
    auto * sampler = llama_sampler_init_greedy();
    std::string result;
    bool ok = batch && sampler;
    for (int pos = 0; ok && pos < count; pos += 256) {
        int n = std::min(256, count - pos);
        ok = batch_tokens(batch, tokens.data() + pos, n, pos)
                && llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) == 0;
    }
    for (int i = 0; ok && i < max_new && !canceled.load(); ++i) {
        llama_token token = llama_sampler_sample(sampler, ctx, -1);
        if (llama_vocab_is_eog(vocab, token)) break;
        char piece[256];
        int n = llama_token_to_piece(vocab, token, piece, sizeof(piece), 0, false);
        if (n < 0) { ok = false; break; }
        result.append(piece, n);
        if (result.find("<|im_end|>") != std::string::npos) break;
        int pos = count + i;
        ok = batch_tokens(batch, &token, 1, pos)
                && llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) == 0;
    }
    if (sampler) llama_sampler_free(sampler);
    if (batch) llama_batch_ext_free(batch);
    llama_free(ctx);
    if (!ok || canceled.load() || result.empty()) return nullptr;
    jbyteArray output = env->NewByteArray(static_cast<jsize>(result.size()));
    if (output) env->SetByteArrayRegion(output, 0, static_cast<jsize>(result.size()),
                                       reinterpret_cast<const jbyte *>(result.data()));
    return output;
} catch (...) {
    return nullptr;
}

extern "C" JNIEXPORT void JNICALL
Java_com_NokiaOld_snake_SnakeLocalModel_nativeCancel(JNIEnv *, jclass) { canceled.store(true); }

extern "C" JNIEXPORT void JNICALL
Java_com_NokiaOld_snake_SnakeLocalModel_nativeRelease(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lock(model_mutex);
    release_model();
}
