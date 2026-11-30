#include "mixer.h"
#include <cassert>
#include <fstream>
#include <iterator>

int main(int argc, char** argv) {
    chrada::Mixer mixer;
    std::array<float, 4800> buffer{};
    mixer.render(buffer.data(), buffer.size(), 48000);
    for (float sample : buffer) assert(sample == 0);

    assert(mixer.enqueue({chrada::Action::Pluck, 0, 69, 1}));
    mixer.render(buffer.data(), buffer.size(), 48000);
    int upwardCrossings = 0;
    for (size_t i = 1; i < buffer.size(); ++i) {
        if (buffer[i - 1] < 0 && buffer[i] >= 0) ++upwardCrossings;
    }
    assert(upwardCrossings == 43 || upwardCrossings == 44);

    assert(mixer.enqueue({chrada::Action::Release, 0}));
    for (int pass = 0; pass < 3; ++pass) mixer.render(buffer.data(), buffer.size(), 48000);
    for (float sample : buffer) assert(sample == 0);

    for (int i = 0; i < 255; ++i) assert(mixer.enqueue({chrada::Action::Pluck, i, 52, 1}));
    assert(!mixer.enqueue({chrada::Action::Release, 0}));
    mixer.render(buffer.data(), buffer.size(), 48000);
    for (float sample : buffer) assert(std::isfinite(sample) && std::abs(sample) <= 1);
    mixer.silence();
    for (int pass = 0; pass < 3; ++pass) mixer.render(buffer.data(), buffer.size(), 48000);
    for (float sample : buffer) assert(sample == 0);
    for (int rate : {44100, 48000, 96000}) {
        for (int effect = 0; effect < chrada::Effects::count; ++effect) {
            chrada::Effects effects;
            effects.set(effect, 0.75f);
            bool changesSignal = false;
            for (int frame = 0; frame < rate; ++frame) {
                const float input = frame < rate / 6
                    ? std::sin(frame * (6.28318530718f * 220 / rate)) * 0.35f : 0;
                const float result = effects.process(input, rate);
                assert(std::isfinite(result));
                assert(std::abs(result) <= 3);
                changesSignal |= std::abs(result - input) > 0.01f;
            }
            assert(changesSignal);
        }
    }
    if (argc > 1) {
        std::ifstream stream(argv[1], std::ios::binary);
        const std::vector<uint8_t> data((std::istreambuf_iterator<char>(stream)),
                                        std::istreambuf_iterator<char>());
        const auto bank = chrada::SampleBank::parse(data.data(), data.size());
        assert(bank && bank->rate == 24000);
        assert(!chrada::SampleBank::parse(data.data(), data.size() - 1));
        for (int string = 0; string < 6; ++string) {
            assert(bank->find(string, 60, 0.15f) != bank->find(string, 60, 1.0f));
        }
        chrada::Mixer sampler(bank.get());
        assert(sampler.enqueue({chrada::Action::Pluck, 5, 64, 0.8f}));
        sampler.render(buffer.data(), buffer.size(), 48000);
        assert(std::any_of(buffer.begin(), buffer.end(), [](float sample) { return std::abs(sample) > 0.005f; }));
        assert(sampler.enqueue({chrada::Action::Release, 5}));
        for (int pass = 0; pass < 3; ++pass) sampler.render(buffer.data(), buffer.size(), 48000);
        for (float sample : buffer) assert(sample == 0);
    }
    if (argc > 2) {
        std::ifstream stream(argv[2], std::ios::binary);
        const std::vector<uint8_t> data((std::istreambuf_iterator<char>(stream)),
                                        std::istreambuf_iterator<char>());
        const auto bank = chrada::SampleBank::parse(data.data(), data.size());
        assert(bank);
        const auto* takeA = bank->find(2, 60, 0.8f, 0);
        const auto* takeB = bank->find(2, 60, 0.8f, 1);
        assert(takeA && takeB && takeA->note == takeB->note && takeA->take != takeB->take);
        assert(bank->find(2, 60, 0.2f, 0) != takeA);
        assert(bank->find(2, 60, 0.8f, 2) == takeA);

        for (auto technique : {chrada::Technique::Mute, chrada::Technique::Slide, chrada::Technique::Legato,
                               chrada::Technique::Bend, chrada::Technique::Vibrato}) {
            chrada::Mixer plain(bank.get()), expressive(bank.get());
            std::array<float, 4800> dry{};
            for (auto* instance : {&plain, &expressive}) {
                assert(instance->enqueue({chrada::Action::Pluck, 0, 55, 0.8f}));
                instance->render(buffer.data(), buffer.size(), 48000);
            }
            assert(plain.enqueue({chrada::Action::Pluck, 0, 60, 0.8f}));
            assert(expressive.enqueue({chrada::Action::Pluck, 0, 60, 0.8f, 0, technique}));
            plain.render(dry.data(), dry.size(), 48000);
            expressive.render(buffer.data(), buffer.size(), 48000);
            assert(dry != buffer);
            for (float sample : buffer) assert(std::isfinite(sample));
        }
    }
}
