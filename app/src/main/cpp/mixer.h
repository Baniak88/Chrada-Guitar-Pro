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
struct Command {
    Action action;
    int string = 0;
    int note = 0;
    float velocity = 0;
    int bank = 0;
};

class Mixer {
public:
    using Banks = std::array<const SampleBank*, 7>;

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
                    if (position + 1 >= voice.sample->pcm.size()) {
                        voice.gain = 0;
                        continue;
                    }
                    const float fraction = voice.phase - position;
                    const float first = voice.sample->pcm[position];
                    sample += voice.gain * (first + fraction * (voice.sample->pcm[position + 1] - first)) / 32768.0f;
                    voice.phase += voice.step;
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
            output[i] = std::clamp(effects.process(sample, sampleRate) + percussion, -1.0f, 1.0f);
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
    };

    static constexpr float circle = 6.28318530718f;
    Banks banks{};
    Effects effects;
    static_assert(std::atomic<float>::is_always_lock_free);
    std::array<std::atomic<float>, Effects::count> levels{};
    std::array<Command, 256> queue{};
    std::array<Voice, 32> voices{};
    std::atomic<unsigned> read{0};
    std::atomic<unsigned> write{0};
    std::atomic<bool> panic{false};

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
            for (auto& voice : voices) {
                if (voice.string == command.string) voice.decay = releaseDecay(rate);
            }
            const int string = command.string % 16;
            const auto sampleString = index == 5 ? string / 2 : (index == 6 ? std::max(0, string - 1) : string);
            const auto* source = bank->find(sampleString, command.note, command.velocity);
            if (source == nullptr) return;
            const float step = bank->rate * std::exp2((command.note - source->note) / 12.0f) / rate;
            *next = {command.string, 0, step, 0.45f + command.velocity * 0.45f, 1, source};
            return;
        }
        const float hz = 440.0f * std::exp2((std::clamp(command.note, 0, 127) - 69) / 12.0f);
        *next = {command.string, 0, circle * std::min(hz, rate / 6.1f) / rate,
                 std::clamp(command.velocity, 0.0f, 1.0f) * 0.12f,
                 std::exp(-2.8f / static_cast<float>(rate))};
    }
};

}
