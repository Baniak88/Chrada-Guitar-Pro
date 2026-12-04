#include <jni.h>
#include <android/asset_manager_jni.h>
#include <memory>
#include <oboe/Oboe.h>
#include "mixer.h"

namespace {
using Collection = std::array<std::unique_ptr<chrada::SampleBank>, 6>;
std::shared_ptr<const Collection> samples;
// Effect settings live here as well as in the mixer, so a stream restarted after a route change,
// focus loss or rotation starts with the effects the player chose instead of a dry signal.
std::array<std::atomic<float>, chrada::Effects::count> effectLevels{};

chrada::Mixer::Banks mixerBanks(const Collection& library) {
    return {library[0].get(), library[1].get(), library[2].get(), library[3].get(),
            library[4].get(), library[0].get(), library[2].get(), library[5].get()};
}

class Output final : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start() {
        if (stream && stream->getState() == oboe::StreamState::Started) return true;
        stop();
        auto bank = std::atomic_load(&samples);
        if (!bank) return false;
        mixer = std::make_unique<chrada::Mixer>(mixerBanks(*bank));
        for (int index = 0; index < chrada::Effects::count; ++index) {
            mixer->setEffect(index, effectLevels[index].load(std::memory_order_relaxed));
        }

        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setSharingMode(oboe::SharingMode::Shared)
            ->setUsage(oboe::Usage::Game)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelCount(1)
            ->setFormatConversionAllowed(true)
            ->setChannelConversionAllowed(true)
            ->setDataCallback(this)
            ->setErrorCallback(this);

        if (builder.openStream(stream) != oboe::Result::OK) return false;
        if (stream->requestStart() == oboe::Result::OK) return true;
        stop();
        return false;
    }

    bool isRunning() const {
        return stream && stream->getState() == oboe::StreamState::Started;
    }

    void stop() {
        if (!stream) return;
        stream->close();
        stream.reset();
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* source, void* data,
                                          int32_t frames) override {
        mixer->render(static_cast<float*>(data), frames, source->getSampleRate());
        return oboe::DataCallbackResult::Continue;
    }

    std::unique_ptr<chrada::Mixer> mixer;
    std::shared_ptr<oboe::AudioStream> stream;
};
Output output;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_chrada_guitar_NativeAudio_prepare(JNIEnv* env, jobject, jobject assets) {
    if (std::atomic_load(&samples)) return true;
    auto* manager = AAssetManager_fromJava(env, assets);
    if (!manager) return false;
    constexpr std::array<const char*, 6> names{"steel.cgs", "nylon.cgs", "electric.cgs", "electric-jazz.cgs", "bass.cgs", "archtop.cgs"};
    auto library = std::make_shared<Collection>();
    for (size_t i = 0; i < names.size(); ++i) {
        std::unique_ptr<AAsset, decltype(&AAsset_close)> asset(
            AAssetManager_open(manager, names[i], AASSET_MODE_BUFFER), AAsset_close);
        if (!asset) return false;
        (*library)[i] = chrada::SampleBank::parse(
            static_cast<const uint8_t*>(AAsset_getBuffer(asset.get())), AAsset_getLength64(asset.get()));
        if (!(*library)[i]) return false;
    }
    std::shared_ptr<const Collection> decoded = std::move(library);
    std::shared_ptr<const Collection> empty;
    std::atomic_compare_exchange_strong(&samples, &empty, decoded);
    return true;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_chrada_guitar_NativeAudio_start(JNIEnv*, jobject) {
    return output.start();
}
extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_stop(JNIEnv*, jobject) {
    output.stop();
}
extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_pluck(JNIEnv*, jobject, jint string, jint note, jfloat velocity, jint bank, jint technique) {
    if (output.stream) output.mixer->enqueue({chrada::Action::Pluck, string, note, velocity, bank, static_cast<chrada::Technique>(technique)});
}
extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_release(JNIEnv*, jobject, jint string) {
    if (output.stream && !output.mixer->enqueue({chrada::Action::Release, string})) {
        output.mixer->silence();
    }
}
extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_tick(JNIEnv*, jobject, jboolean accent) {
    if (output.stream) {
        output.mixer->enqueue({chrada::Action::Tick, -1, accent ? 1400 : 1000, 1});
    }
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_chrada_guitar_NativeAudio_createRender(JNIEnv*, jobject) {
    auto bank = std::atomic_load(&samples);
    if (!bank) return 0;
    return reinterpret_cast<jlong>(new chrada::Mixer(mixerBanks(*bank)));
}

extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_renderEvent(JNIEnv*, jobject, jlong handle,
                                               jint string, jint note, jint velocity, jint bank, jint technique) {
    auto* mixer = reinterpret_cast<chrada::Mixer*>(handle);
    if (velocity == 0) mixer->enqueue({chrada::Action::Release, string});
    else mixer->enqueue({chrada::Action::Pluck, string, note, velocity / 127.0f, bank, static_cast<chrada::Technique>(technique)});
}

extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_renderFrames(JNIEnv* env, jobject, jlong handle,
                                                jshortArray data, jint frames, jint rate) {
    constexpr int capacity = 512;
    if (frames < 0 || frames > capacity || frames > env->GetArrayLength(data)) return;
    auto* mixer = reinterpret_cast<chrada::Mixer*>(handle);
    std::array<float, capacity> output{};
    std::array<jshort, capacity> pcm{};
    mixer->render(output.data(), frames, rate);
    for (int i = 0; i < frames; ++i) pcm[i] = std::lround(output[i] * 32767);
    env->SetShortArrayRegion(data, 0, frames, pcm.data());
}

extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_destroyRender(JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<chrada::Mixer*>(handle);
}

extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_setEffect(JNIEnv*, jobject, jint index, jfloat amount) {
    if (index < 0 || index >= chrada::Effects::count) return;
    effectLevels[index].store(amount, std::memory_order_relaxed);
    if (output.stream) output.mixer->setEffect(index, amount);
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_chrada_guitar_NativeAudio_effectLevel(JNIEnv*, jobject, jint index) {
    if (index < 0 || index >= chrada::Effects::count) return -1;
    return output.mixer ? output.mixer->effect(index) : effectLevels[index].load(std::memory_order_relaxed);
}

extern "C" JNIEXPORT void JNICALL
Java_com_chrada_guitar_NativeAudio_setRenderEffect(JNIEnv*, jobject, jlong handle, jint index, jfloat amount) {
    reinterpret_cast<chrada::Mixer*>(handle)->setEffect(index, amount);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_chrada_guitar_NativeAudio_isRunning(JNIEnv*, jobject) {
    return output.isRunning();
}
