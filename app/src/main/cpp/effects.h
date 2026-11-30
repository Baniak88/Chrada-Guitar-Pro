#pragma once

#include <algorithm>
#include <array>
#include <cmath>

namespace chrada {
class Effects {
public:
    static constexpr int count = 20;

    void set(int index, float amount) {
        if (index >= 0 && index < count) {
            amounts[index] = std::clamp(amount, 0.0f, 1.0f);
        }
    }

    float process(float input, int rate) {
        const float gate = amounts[5];
        if (gate > 0) {
            envelopeGate = std::max(std::abs(input), envelopeGate * (1 - 24.0f / rate));
            const float target = envelopeGate > gate * 0.09f ? 1.0f : 0.0f;
            open += (target - open) * (target > open ? 560.0f : 60.0f) / rate;
            input *= open;
        }
        const float compressor = amounts[3];
        if (compressor > 0) {
            envelopeComp += (std::abs(input) - envelopeComp) * (std::abs(input) > envelopeComp ? 220.0f : 10.0f) / rate;
            const float threshold = 0.32f - compressor * 0.24f;
            const float above = std::max(envelopeComp - threshold, 0.0f);
            input *= (1 + compressor * 0.38f) / (1 + above * compressor * 9);
        }
        if (amounts[0] > 0) {
            const float drive = 1 + 12 * amounts[0];
            const float driven = input * drive;
            input = driven / (1 + std::abs(driven));
        }
        if (amounts[1] > 0) {
            input = std::clamp(input * (1 + 26 * amounts[1]), -0.52f, 0.52f);
        }
        if (amounts[2] > 0) {
            const float drive = 1 + 60 * amounts[2];
            input = std::tanh(drive * (input + 0.025f)) - std::tanh(drive * 0.025f);
            input *= 0.64f;
        }
        if (amounts[15] > 0) {
            const float rectified = std::abs(input);
            octaveDc += (rectified - octaveDc) * 30.0f / rate;
            input = input * (1 - 0.55f * amounts[15]) + (rectified - octaveDc) * 1.5f * amounts[15];
        }
        if (amounts[16] > 0) {
            ringPhase += 6.28318530718f * (160 + 640 * amounts[16]) / rate;
            if (ringPhase >= 6.28318530718f) ringPhase -= 6.28318530718f;
            input = input * (1 - amounts[16]) + input * std::sin(ringPhase) * amounts[16];
        }
        if (amounts[17] > 0) {
            const float levels = std::pow(2.0f, 12 - 9 * amounts[17]);
            const int hold = 1 + static_cast<int>(amounts[17] * 15 * rate / 44100.0f);
            if (++crushCount >= hold) {
                crushCount = 0;
                crushHeld = std::round(input * levels) / levels;
            }
            input = crushHeld;
        }
        if (amounts[13] > 0) {
            ampLow += (input - ampLow) * std::min(4200.0f / rate, 0.9f);
            input = std::tanh((input - 0.64f * ampLow) * (1.5f + 12 * amounts[13]))
                  + 0.38f * ampLow;
        }
        if (amounts[14] > 0) {
            cabBass += (input - cabBass) * 450.0f / rate;
            const float k = std::min((23000 - 13000 * amounts[14]) / rate, 0.9f);
            cabCone += (input - cabBass - cabCone) * k;
            cabOutput += (cabCone - cabOutput) * k;
            input = cabOutput;
        }
        if (amounts[19] > 0) {
            const float cutoff = 9000 - 8400 * amounts[19];
            toneLow += (input - toneLow) * (1 - std::exp(-6.28318530718f * cutoff / rate));
            input = toneLow;
        }
        if (amounts[4] > 0) {
            eqLow += (input - eqLow) * 1650.0f / rate;
            input = eqLow * (1 - 0.45f * amounts[4]) + (input - eqLow) * (1 + 1.1f * amounts[4]);
        }
        if (amounts[12] > 0) {
            const float sweep = lfo(wahPhase, 1.4f, rate);
            const float k = std::min((1300 + 5300 * sweep) / rate, 0.3f);
            wahLow += k * wahBand;
            wahBand += k * (input - wahLow - 0.8f * wahBand);
            input = input * (1 - amounts[12]) + wahBand * amounts[12];
        }
        if (amounts[8] > 0) {
            float phased = input;
            const float coefficient = 0.15f + lfo(phaserPhase, 0.43f, rate) * 0.69f;
            for (float& state : phaser) {
                const float out = state - coefficient * phased;
                state = phased + coefficient * out;
                phased = out;
            }
            input += phased * amounts[8] * 0.65f;
        }
        if (amounts[9] > 0) input *= 1 - lfo(tremoloPhase, 4.7f, rate) * amounts[9];
        if (amounts[18] > 0) {
            const float shifted = tap(vibe, vibePosition,
                (0.002f + lfo(vibePhase, 5.6f, rate) * 0.0045f * amounts[18]) * rate);
            vibe[vibePosition] = input;
            vibePosition = (vibePosition + 1) % vibe.size();
            input = shifted;
        }
        const float chorus = amounts[6];
        const float flanger = amounts[7];
        if (chorus > 0 || flanger > 0) {
            const float chorusTap = chorus > 0 ?
                tap(modulation, modPosition, (0.016f + lfo(chorusPhase, 0.86f, rate) * 0.008f) * rate) : 0;
            const float flangeTap = flanger > 0 ?
                tap(modulation, modPosition, (0.001f + lfo(flangerPhase, 0.29f, rate) * 0.004f) * rate) : 0;
            modulation[modPosition] = input + flangeTap * flanger * 0.52f;
            modPosition = (modPosition + 1) % modulation.size();
            input += chorusTap * chorus * 0.55f + flangeTap * flanger * 0.63f;
        }
        if (amounts[10] > 0) {
            const float echo = tap(delay, delayPosition, (0.12f + 0.32f * amounts[10]) * rate);
            delay[delayPosition] = input + echo * (0.24f + amounts[10] * 0.36f);
            delayPosition = (delayPosition + 1) % delay.size();
            input += echo * amounts[10] * 0.64f;
        }
        if (amounts[11] > 0) {
            constexpr std::array<float, 4> times{0.0297f, 0.0371f, 0.0411f, 0.0437f};
            float wet = 0;
            for (size_t i = 0; i < room.size(); ++i) {
                const float reflected = tap(room[i], roomPosition, times[i] * rate);
                damp[i] += (reflected - damp[i]) * 0.35f;
                room[i][roomPosition] = input * 0.45f + damp[i] * (0.44f + 0.32f * amounts[11]);
                wet += reflected;
            }
            roomPosition = (roomPosition + 1) % room.front().size();
            input += wet * amounts[11] * 0.33f;
        }
        return input;
    }

private:
    template<size_t N>
    static float tap(const std::array<float, N>& buffer, size_t position, float frames) {
        const float offset = std::clamp(frames, 1.0f, static_cast<float>(N - 2));
        const auto whole = static_cast<size_t>(offset);
        const float fraction = offset - whole;
        const float near = buffer[(position + N - whole) % N];
        const float far = buffer[(position + N - whole - 1) % N];
        return near + fraction * (far - near);
    }

    static float lfo(float& phase, float hz, int rate) {
        phase += 6.28318530718f * hz / rate;
        if (phase >= 6.28318530718f) phase -= 6.28318530718f;
        return 0.5f + 0.5f * std::sin(phase);
    }

    std::array<float, count> amounts{};
    std::array<float, 4096> modulation{};
    std::array<float, 2048> vibe{};
    std::array<float, 65536> delay{};
    std::array<std::array<float, 8192>, 4> room{};
    std::array<float, 4> damp{}, phaser{};
    size_t modPosition = 0, delayPosition = 0, roomPosition = 0, vibePosition = 0;
    int crushCount = 0;
    float octaveDc = 0, ringPhase = 0, crushHeld = 0, toneLow = 0, vibePhase = 0;
    float envelopeGate = 0, envelopeComp = 0, open = 0;
    float eqLow = 0, wahLow = 0, wahBand = 0, ampLow = 0, cabBass = 0, cabCone = 0, cabOutput = 0;
    float wahPhase = 0, chorusPhase = 0, flangerPhase = 0, phaserPhase = 0, tremoloPhase = 0;
};
}
