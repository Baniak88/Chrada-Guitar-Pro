#pragma once

#include <algorithm>
#include <array>
#include <cmath>

namespace chrada {

/** RBJ biquad (transposed direct form II). Coefficients are recomputed only when the sample rate changes. */
struct Biquad {
    float b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0, z1 = 0, z2 = 0;

    float process(float x) {
        const float y = b0 * x + z1;
        z1 = b1 * x - a1 * y + z2;
        z2 = b2 * x - a2 * y;
        return y;
    }

    void lowpass(float hz, float q, float rate) { design(0, hz, q, 0, rate); }
    void highpass(float hz, float q, float rate) { design(1, hz, q, 0, rate); }
    void peak(float hz, float q, float gainDb, float rate) { design(2, hz, q, gainDb, rate); }
    void lowShelf(float hz, float gainDb, float rate) { design(3, hz, 0.707f, gainDb, rate); }
    void highShelf(float hz, float gainDb, float rate) { design(4, hz, 0.707f, gainDb, rate); }

private:
    void design(int type, float hz, float q, float gainDb, float rate) {
        const float w = 6.28318530718f * std::clamp(hz, 10.0f, rate * 0.45f) / rate;
        const float cosw = std::cos(w);
        const float alpha = std::sin(w) / (2 * q);
        const float a = std::pow(10.0f, gainDb / 40);
        float n0, n1, n2, d0, d1, d2;
        switch (type) {
            case 0: n0 = (1 - cosw) / 2; n1 = 1 - cosw; n2 = n0; d0 = 1 + alpha; d1 = -2 * cosw; d2 = 1 - alpha; break;
            case 1: n0 = (1 + cosw) / 2; n1 = -(1 + cosw); n2 = n0; d0 = 1 + alpha; d1 = -2 * cosw; d2 = 1 - alpha; break;
            case 2: n0 = 1 + alpha * a; n1 = -2 * cosw; n2 = 1 - alpha * a;
                    d0 = 1 + alpha / a; d1 = -2 * cosw; d2 = 1 - alpha / a; break;
            default: {
                const float root = 2 * std::sqrt(a) * alpha;
                const float sign = type == 3 ? 1.0f : -1.0f;
                n0 = a * ((a + 1) - sign * (a - 1) * cosw + root);
                n1 = sign * 2 * a * ((a - 1) - sign * (a + 1) * cosw);
                n2 = a * ((a + 1) - sign * (a - 1) * cosw - root);
                d0 = (a + 1) + sign * (a - 1) * cosw + root;
                d1 = -sign * 2 * ((a - 1) + sign * (a + 1) * cosw);
                d2 = (a + 1) + sign * (a - 1) * cosw - root;
            }
        }
        b0 = n0 / d0; b1 = n1 / d0; b2 = n2 / d0; a1 = d1 / d0; a2 = d2 / d0;
    }
};

/** Smooth saturation without the cost of std::tanh; exact limit of +-1 beyond |x| = 3. */
inline float softClip(float x) {
    if (x <= -3) return -1;
    if (x >= 3) return 1;
    const float square = x * x;
    return x * (27 + square) / (27 + 9 * square);
}

/**
 * Nonlinear stage run at 4x the host rate: linear upsampling, the waveshaper, then two cascaded
 * low-pass biquads (fourth order) below the host Nyquist before decimation. This keeps the harmonics
 * created by clipping from folding back as inharmonic aliasing ("fizz") at 44.1/48 kHz.
 */
struct Oversampler {
    static constexpr int factor = 4;
    Biquad first, second;
    float previous = 0;

    void prepare(float rate) {
        const float cutoff = std::min(rate * 0.43f, 19000.0f);
        first.lowpass(cutoff, 0.5412f, rate * factor);
        second.lowpass(cutoff, 1.3066f, rate * factor);
    }

    template<class Shape>
    float process(float input, Shape shape) {
        float output = 0;
        for (int k = 1; k <= factor; ++k) {
            const float sample = previous + (input - previous) * (static_cast<float>(k) / factor);
            output = second.process(first.process(shape(sample)));
        }
        previous = input;
        return output;
    }
};

class Effects {
public:
    static constexpr int count = 20;

    void set(int index, float amount) {
        if (index >= 0 && index < count) {
            targets[index] = std::clamp(amount, 0.0f, 1.0f);
        }
    }

    float process(float input, int rate) {
        if (rate != preparedRate) prepare(rate);
        for (int index = 0; index < count; ++index) {
            const float difference = targets[index] - amounts[index];
            amounts[index] = std::abs(difference) < 0.0005f ? targets[index] : amounts[index] + difference * smoothing;
        }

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
            // Mid-hump overdrive: tighten the bass before clipping, asymmetric soft clip, smooth top end after.
            const float amount = amounts[0];
            const float tightened = overdriveLow.process(input) * (0.55f + 0.45f * (1 - amount)) + overdriveMid.process(input);
            const float drive = 1 + 14 * amount;
            const float clipped = overdriveStage.process(tightened, [drive](float x) {
                return softClip(drive * x + 0.08f) - softClip(0.08f);
            });
            input = overdriveTone.process(clipped) * (0.78f - 0.16f * amount);
        }
        if (amounts[1] > 0) {
            const float amount = amounts[1];
            const float drive = 2 + 60 * amount;
            const float shaped = distortionStage.process(distortionIn.process(input), [drive](float x) {
                const float y = drive * x;
                return softClip(y * 0.5f) * 0.6f + softClip(y * 1.6f) * 0.4f;
            });
            input = distortionTone.process(distortionScoop.process(shaped)) * 0.5f;
        }
        if (amounts[2] > 0) {
            const float drive = 2 + 70 * amounts[2];
            const float shaped = fuzzStage.process(input, [drive](float x) {
                const float y = drive * (x + 0.03f);
                return (y > 0 ? softClip(y) : softClip(y * 0.7f) * 0.85f) - softClip(drive * 0.03f);
            });
            input = fuzzTone.process(fuzzDc.process(shaped)) * 0.55f;
        }
        if (amounts[15] > 0) {
            const float rectified = std::abs(input);
            octaveDc += (rectified - octaveDc) * 30.0f / rate;
            input = input * (1 - 0.55f * amounts[15]) + octaveTone.process(rectified - octaveDc) * 1.5f * amounts[15];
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
            // Preamp: coupling high-pass, two soft gain stages, then a passive-style tone stack.
            const float amount = amounts[13];
            const float gain = 1.5f + 12 * amount;
            const float pre = ampCoupling.process(input);
            const float driven = ampStage.process(pre, [gain](float x) {
                return softClip(softClip(x * gain) * 1.8f + 0.05f) - softClip(0.05f);
            });
            input = ampTreble.process(ampMid.process(ampBass.process(driven))) * (0.7f - 0.1f * amount);
        }
        if (amounts[14] > 0) {
            const float amount = amounts[14];
            const float cabinet = cabLowCut.process(cabPresence.process(cabResonance.process(input)));
            const float speaker = cabHighCut.process(cabHighCut2.process(cabinet));
            input = input * (1 - amount) + speaker * amount;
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
            const float k = 2 * std::sin(3.14159265f * std::min(400 + 1800 * sweep, rate * 0.16f) / rate);
            wahLow += k * wahBand;
            wahBand += k * (input - wahLow - 0.25f * wahBand);
            input = input * (1 - amounts[12]) + wahBand * 0.4f * amounts[12];
        }
        if (amounts[8] > 0) {
            float phased = input + phaserFeedback * 0.35f * amounts[8];
            const float coefficient = 0.15f + lfo(phaserPhase, 0.43f, rate) * 0.69f;
            for (float& state : phaser) {
                const float out = state - coefficient * phased;
                state = phased + coefficient * out;
                phased = out;
            }
            phaserFeedback = phased;
            input += phased * amounts[8] * 0.65f;
        }
        if (amounts[9] > 0) {
            // Rounded (not triangular-edged) amplitude modulation, as on optical tremolo circuits.
            const float wave = lfo(tremoloPhase, 4.7f, rate);
            input *= 1 - wave * wave * (3 - 2 * wave) * amounts[9];
        }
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
            // Two chorus taps on detuned LFOs give a wider, less "seasick" ensemble than a single tap.
            const float chorusTap = chorus > 0 ?
                0.5f * (tap(modulation, modPosition, (0.014f + lfo(chorusPhase, 0.86f, rate) * 0.007f) * rate)
                      + tap(modulation, modPosition, (0.021f + lfo(chorusPhase2, 0.61f, rate) * 0.006f) * rate)) : 0;
            const float flangeTap = flanger > 0 ?
                tap(modulation, modPosition, (0.001f + lfo(flangerPhase, 0.29f, rate) * 0.004f) * rate) : 0;
            modulation[modPosition] = input + flangeTap * flanger * 0.52f;
            modPosition = (modPosition + 1) % modulation.size();
            input += chorusTap * chorus * 0.6f + flangeTap * flanger * 0.63f;
        }
        if (amounts[10] > 0) {
            // Analog-style delay: each repeat is darker and loses low end, like a tape/BBD echo.
            const float echo = tap(delay, delayPosition, (0.12f + 0.32f * amounts[10]) * rate);
            const float repeat = delayLowCut.process(delayHighCut.process(echo));
            delay[delayPosition] = input + softClip(repeat * (0.24f + amounts[10] * 0.36f));
            delayPosition = (delayPosition + 1) % delay.size();
            input += echo * amounts[10] * 0.64f;
        }
        if (amounts[11] > 0) {
            input += reverb(input, amounts[11]) * amounts[11];
        }
        return input;
    }

private:
    static constexpr std::array<int, 8> combTuning{1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
    static constexpr std::array<int, 4> allpassTuning{556, 441, 341, 225};
    static constexpr int combSize = 4096;
    static constexpr int allpassSize = 2048;
    static constexpr int predelaySize = 8192;

    void prepare(int rate) {
        preparedRate = rate;
        const float r = static_cast<float>(rate);
        smoothing = 1 - std::exp(-1 / (0.015f * r));
        overdriveLow.lowpass(720, 0.707f, r);
        overdriveMid.highpass(720, 0.707f, r);
        overdriveTone.lowpass(5200, 0.6f, r);
        overdriveStage.prepare(r);
        distortionIn.highpass(110, 0.707f, r);
        distortionScoop.peak(750, 0.8f, -4, r);
        distortionTone.lowpass(4800, 0.75f, r);
        distortionStage.prepare(r);
        fuzzDc.highpass(30, 0.707f, r);
        fuzzTone.lowpass(5600, 0.6f, r);
        fuzzStage.prepare(r);
        octaveTone.lowpass(3600, 0.707f, r);
        ampCoupling.highpass(80, 0.707f, r);
        ampBass.lowShelf(160, 2.5f, r);
        ampMid.peak(650, 0.9f, -3, r);
        ampTreble.highShelf(2600, 2, r);
        ampStage.prepare(r);
        cabResonance.peak(110, 1.4f, 4, r);
        cabPresence.peak(2300, 1.1f, 3, r);
        cabLowCut.highpass(75, 0.707f, r);
        cabHighCut.lowpass(4600, 0.707f, r);
        cabHighCut2.lowpass(6200, 0.9f, r);
        delayHighCut.lowpass(3200, 0.707f, r);
        delayLowCut.highpass(120, 0.707f, r);
        const float scale = r / 44100.0f;
        for (size_t i = 0; i < combTuning.size(); ++i) combLength[i] = std::min(static_cast<int>(combTuning[i] * scale), combSize);
        for (size_t i = 0; i < allpassTuning.size(); ++i) allpassLength[i] = std::min(static_cast<int>(allpassTuning[i] * scale), allpassSize);
        predelayLength = std::clamp(static_cast<int>(0.018f * r), 1, predelaySize - 1);
        for (auto& index : combIndex) index = 0;
        for (auto& index : allpassIndex) index = 0;
    }

    /** Freeverb-style plate: 8 damped parallel combs and 4 series allpass diffusers after a short pre-delay. */
    float reverb(float input, float amount) {
        predelay[predelayPosition] = input;
        predelayPosition = (predelayPosition + 1) % predelaySize;
        const float delayed = predelay[(predelayPosition + predelaySize - predelayLength) % predelaySize];
        const float feedback = 0.74f + 0.2f * amount;
        constexpr float damping = 0.32f;
        const float in = delayed * 0.03f;
        float wet = 0;
        for (size_t i = 0; i < combTuning.size(); ++i) {
            auto& buffer = comb[i];
            const int position = combIndex[i];
            const float out = buffer[position];
            combStore[i] = out * (1 - damping) + combStore[i] * damping;
            buffer[position] = in + combStore[i] * feedback;
            combIndex[i] = (position + 1) % combLength[i];
            wet += out;
        }
        for (size_t i = 0; i < allpassTuning.size(); ++i) {
            auto& buffer = allpass[i];
            const int position = allpassIndex[i];
            const float stored = buffer[position];
            buffer[position] = wet + stored * 0.5f;
            wet = stored - wet;
            allpassIndex[i] = (position + 1) % allpassLength[i];
        }
        return wet * 1.1f;
    }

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

    int preparedRate = 0;
    float smoothing = 1;
    std::array<float, count> amounts{}, targets{};
    std::array<float, 4096> modulation{};
    std::array<float, 2048> vibe{};
    std::array<float, 65536> delay{};
    std::array<std::array<float, combSize>, 8> comb{};
    std::array<std::array<float, allpassSize>, 4> allpass{};
    std::array<float, predelaySize> predelay{};
    std::array<float, 8> combStore{};
    std::array<int, 8> combIndex{}, combLength{};
    std::array<int, 4> allpassIndex{}, allpassLength{};
    std::array<float, 4> phaser{};
    int predelayLength = 1;
    size_t predelayPosition = 0;
    Biquad overdriveLow, overdriveMid, overdriveTone, distortionIn, distortionScoop, distortionTone, fuzzDc, fuzzTone,
           octaveTone, ampCoupling, ampBass, ampMid, ampTreble, cabResonance, cabPresence, cabLowCut, cabHighCut,
           cabHighCut2, delayHighCut, delayLowCut;
    Oversampler overdriveStage, distortionStage, fuzzStage, ampStage;
    size_t modPosition = 0, delayPosition = 0, vibePosition = 0;
    int crushCount = 0;
    float octaveDc = 0, ringPhase = 0, crushHeld = 0, toneLow = 0, vibePhase = 0, phaserFeedback = 0;
    float envelopeGate = 0, envelopeComp = 0, open = 0;
    float eqLow = 0, wahLow = 0, wahBand = 0;
    float wahPhase = 0, chorusPhase = 0, chorusPhase2 = 1.7f, flangerPhase = 0, phaserPhase = 0, tremoloPhase = 0;
};
}
