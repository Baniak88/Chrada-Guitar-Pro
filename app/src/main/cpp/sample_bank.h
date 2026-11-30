#pragma once

#include <algorithm>
#include <array>
#include <cstddef>
#include <cstdint>
#include <cstdlib>
#include <memory>
#include <vector>

namespace chrada {
struct Sample {
    int note;
    int take;
    std::vector<int16_t> pcm;
};

class SampleBank {
public:
    int rate = 0;

    static std::unique_ptr<SampleBank> parse(const uint8_t* data, size_t size) {
        if (data == nullptr || size < 12 || u32(data) != 0x31534743) return nullptr;
        const auto rate = u32(data + 4);
        const auto count = u32(data + 8);
        if (rate < 8000 || rate > 96000 || count == 0 || count > 2000) return nullptr;
        auto result = std::make_unique<SampleBank>();
        result->rate = static_cast<int>(rate);
        size_t position = 12;
        for (uint32_t sample = 0; sample < count; ++sample) {
            if (size - position < 8) return nullptr;
            const auto* header = data + position;
            const auto length = u32(header + 4);
            const auto string = header[0];
            const auto note = header[1];
            const auto layer = header[2];
            const auto take = header[3];
            position += 8;
            if (string >= 6 || note >= 128 || layer >= 3 || take >= 8 || length < 2 ||
                length > rate * 10 || length > (size - position) / 2) return nullptr;
            auto& destination = result->sounds[string][layer];
            if (std::any_of(destination.begin(), destination.end(),
                            [note, take](const Sample& item) { return item.note == note && item.take == take; })) return nullptr;
            Sample entry{note, take, std::vector<int16_t>(length)};
            for (uint32_t i = 0; i < length; ++i) {
                const int value = data[position] | (data[position + 1] << 8);
                entry.pcm[i] = static_cast<int16_t>(value >= 32768 ? value - 65536 : value);
                position += 2;
            }
            destination.push_back(std::move(entry));
        }
        if (position != size) return nullptr;
        if (result->sounds[0][0].empty()) return nullptr;
        size_t firstString = 0;
        for (const auto& layer : result->sounds[0]) firstString += layer.size();
        const bool rootOnly = count == firstString;
        if (!rootOnly) {
            for (const auto& string : result->sounds) {
                for (const auto& layer : string) if (layer.empty()) return nullptr;
            }
        }
        return result;
    }

    const Sample* find(int string, int note, float velocity, unsigned round = 0) const {
        const int midiVelocity = std::clamp(static_cast<int>(velocity * 127 + 0.5f), 1, 127);
        const int layer = midiVelocity <= 48 ? 0 : (midiVelocity <= 96 ? 1 : 2);
        const auto& mapped = sounds[std::clamp(string, 0, 5)][layer];
        const auto& fallback = sounds[0][layer].empty() ? sounds[0][0] : sounds[0][layer];
        const auto& candidates = mapped.empty() ? fallback : mapped;
        auto closest = std::min_element(candidates.begin(), candidates.end(),
            [note](const Sample& first, const Sample& second) {
                return std::abs(first.note - note) < std::abs(second.note - note);
            });
        if (closest == candidates.end()) return nullptr;
        const int root = closest->note;
        const auto takes = std::count_if(candidates.begin(), candidates.end(),
                                         [root](const Sample& sample) { return sample.note == root; });
        auto remaining = round % takes;
        for (const auto& sample : candidates) {
            if (sample.note == root && remaining-- == 0) return &sample;
        }
        return &*closest;
    }

private:
    static uint32_t u32(const uint8_t* data) {
        return uint32_t{data[0]} | (uint32_t{data[1]} << 8) |
               (uint32_t{data[2]} << 16) | (uint32_t{data[3]} << 24);
    }

    std::array<std::array<std::vector<Sample>, 3>, 6> sounds;
};
}
