#pragma once

#include <algorithm>
#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
#include "sample_bank.h"
#include "effects.h"

namespace chrada {

enum class Action { Pluck, Release, Tick };
enum class Technique { Pick, Mute, Slide, Legato, Bend, Vibrato };
struct Command {
    Action action;
    int string = 0;
    int note = 0;
    float velocity = 0;
    int bank = 0;
    Technique technique = Technique::Pick;
};

class Mixer {
public:
    using Banks = std::array<const SampleBank*, 8>;

    Mixer() = default;
    explicit Mixer(const SampleBank* bank) { banks[0] = bank; }
    explicit Mixer(Banks sounds) : banks(sounds) {}

    bool enqueue(Command command) {
        auto current = write.load(std::memory_order_relaxed);
        auto next = (current + 1) % queue.size();
        if (next == read.load(std::memory_order_acquire)) return false;
        queue[current] = command;
        write.store(next, std::memory_order_release);
        return true;
    }

    void setEffect(int index, float value) {
        if (index >= 0 && index < Effects::count) levels[index].store(value, std::memory_order_relaxed);
    }

    float effect(int index) const {
        return index >= 0 && index < Effects::count ? levels[index].load(std::memory_order_relaxed) : -1;
    }

    void silence() { panic.store(true, std::memory_order_release); }

    void render(float* output, int count, int sampleRate) {
        const auto end = write.load(std::memory_order_acquire);
        auto current = read.load(std::memory_order_relaxed);
        while (current != end) {
            apply(queue[current], sampleRate);
            current = (current + 1) % queue.size();
        }
        read.store(current, std::memory_order_release);
        if (panic.exchange(false, std::memory_order_acq_rel)) {
            for (auto& voice : voices) voice.decay = releaseDecay(sampleRate);
        }

        for (int index = 0; index < Effects::count; ++index) {
            effects.set(index, levels[index].load(std::memory_order_relaxed));
        }
        for (int i = 0; i < count; ++i) {
            float sample = 0;
            float percussion = 0;
            for (auto& voice : voices) {
                if (voice.gain < 0.0001f) continue;
                if (voice.sample != nullptr) {
                    const auto position = static_cast<size_t>(voice.phase);
                    const auto& pcm = voice.sample->pcm;
                    if (position + 2 >= pcm.size()) {
                        voice.gain = 0;
                        continue;
                    }
                    // 4-point Hermite interpolation: far less high-frequency imaging and dulling than
                    // linear interpolation when samples are pitched across the neck.
                    const float t = voice.phase - position;
                    const float y0 = position > 0 ? pcm[position - 1] : pcm[position];
                    const float y1 = pcm[position];
                    const float y2 = pcm[position + 1];
                    const float y3 = pcm[position + 2];
                    const float c1 = 0.5f * (y2 - y0);
                    const float c2 = y0 - 2.5f * y1 + 2 * y2 - 0.5f * y3;
                    const float c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2);
                    float signal = (((c3 * t + c2) * t + c1) * t + y1) / 32768.0f;
                    if (voice.technique == Technique::Mute) {
                        voice.filtered += (signal - voice.filtered) * (5900.0f / sampleRate);
                        signal = voice.filtered;
                    }
                    const float elapsed = voice.age / static_cast<float>(sampleRate);
                    sample += voice.gain * std::min(elapsed * 750.0f, 1.0f) * signal;
                    float step = voice.step;
                    if (voice.technique == Technique::Slide && elapsed < 0.12f) {
                        step += (voice.slideStart - step) * (1 - elapsed / 0.12f);
                    } else if (voice.technique == Technique::Bend) {
                        step *= 1 + 0.12246f * std::clamp((elapsed - 0.045f) / 0.19f, 0.0f, 1.0f);
                    } else if (voice.technique == Technique::Vibrato) {
                        const float depth = std::clamp((elapsed - 0.06f) * 4, 0.0f, 1.0f) * 0.018f;
                        step *= 1 + depth * std::sin(circle * 5.4f * elapsed);
                    }
                    voice.phase += step;
                    ++voice.age;
                    voice.gain *= voice.decay;
                    continue;
                }
                const float phase = voice.phase;
                const float tone = voice.gain * (std::sin(phase) + 0.26f * std::sin(2 * phase)
                                                  + 0.11f * std::sin(3 * phase));
                if (voice.string == -1) percussion += tone;
                else sample += tone;
                voice.phase += voice.step;
                if (voice.phase >= circle) voice.phase -= circle;
                voice.gain *= voice.decay;
            }
            output[i] = limit(effects.process(sample, sampleRate) + percussion);
        }
    }

private:
    struct Voice {
        int string = -1;
        float phase = 0;
        float step = 0;
        float gain = 0;
        float decay = 0;
        const Sample* sample = nullptr;
        Technique technique = Technique::Pick;
        int note = -1;
        int age = 0;
        float slideStart = 0;
        float filtered = 0;
    };

    static constexpr float circle = 6.28318530718f;
    Banks banks{};
    std::array<unsigned, 16> rounds{};
    Effects effects;
    static_assert(std::atomic<float>::is_always_lock_free);
    std::array<std::atomic<float>, Effects::count> levels{};
    std::array<Command, 256> queue{};
    std::array<Voice, 32> voices{};
    std::atomic<unsigned> read{0};
    std::atomic<unsigned> write{0};
    std::atomic<bool> panic{false};

    /** Transparent below 0.8, then a smooth knee that approaches but never exceeds full scale (no hard clipping). */
    static float limit(float x) {
        const float magnitude = std::abs(x);
        if (magnitude <= 0.8f) return x;
        const float over = (magnitude - 0.8f) / 0.2f;
        const float shaped = 0.8f + 0.2f * over / (1 + over);
        return x < 0 ? -shaped : shaped;
    }

    static float releaseDecay(int rate) {
        return std::exp(-45.0f / static_cast<float>(rate));
    }

    void apply(const Command& command, int rate) {
        if (command.action == Action::Release) {
            for (auto& voice : voices) {
                if (voice.string == command.string) voice.decay = releaseDecay(rate);
            }
            return;
        }
        auto next = std::min_element(voices.begin(), voices.end(),
            [](const Voice& first, const Voice& second) { return first.gain < second.gain; });
        if (command.action == Action::Tick) {
            *next = {-1, 0, circle * command.note / rate, 0.19f, std::exp(-85.0f / rate)};
            return;
        }
        const int index = std::clamp(command.bank, 0, static_cast<int>(banks.size()) - 1);
        const auto* bank = banks[index];
        if (bank != nullptr) {
            int previous = -1;
            int youngest = INT32_MAX;
            for (auto& voice : voices) {
                if (voice.string == command.string) {
                    if (voice.gain > 0.003f && voice.age < youngest) {
                        youngest = voice.age;
                        previous = voice.note;
                    }
                    voice.decay = releaseDecay(rate);
                }
            }
            const int string = command.string % 16;
            const auto sampleString = index == 5 ? string / 2 : (index == 6 ? std::max(0, string - 1) : string);
            const auto* source = bank->find(sampleString, command.note, command.velocity, rounds[string]++);
            if (source == nullptr) return;
            const float step = bank->rate * std::exp2((command.note - source->note) / 12.0f) / rate;
            *next = {command.string, 0, step, 0.45f + command.velocity * 0.45f, 1, source};
            next->technique = command.technique;
            next->note = command.note;
            next->slideStart = step;
            if (command.technique == Technique::Mute) {
                next->decay = std::exp(-34.0f / rate);
            } else if (command.technique == Technique::Slide && previous >= 0) {
                next->slideStart = step * std::exp2(std::clamp(previous - command.note, -12, 12) / 12.0f);
                next->phase = std::min(0.018f * bank->rate, source->pcm.size() * 0.1f);
            } else if (command.technique == Technique::Legato && previous >= 0) {
                next->phase = std::min(0.034f * bank->rate, source->pcm.size() * 0.12f);
                next->gain *= 0.83f;
            }
            return;
        }
        const float hz = 440.0f * std::exp2((std::clamp(command.note, 0, 127) - 69) / 12.0f);
        *next = {command.string, 0, circle * std::min(hz, rate / 6.1f) / rate,
                 std::clamp(command.velocity, 0.0f, 1.0f) * 0.12f,
                 std::exp(-2.8f / static_cast<float>(rate))};
    }
};

}
