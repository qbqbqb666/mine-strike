package dev.minestrike.skins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.ALC10;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.AL11.AL_SEC_OFFSET;

final class MusicPreview {
    final String id;
    private long context;
    private int source, buffer;
    private float position, duration;
    private boolean playing, dragging, failed;
    private volatile boolean closed;

    MusicPreview(String id) {
        this.id = id;
        Minecraft.m_91087_().execute(this::load);
    }

    private void load() {
        if (closed) return;
        Minecraft mc = Minecraft.m_91087_();
        var event = mc.m_91106_().m_120384_(new ResourceLocation(id));
        if (event == null) { failed = true; return; }
        var path = event.m_213718_(SoundInstance.m_235150_()).m_119790_();
        new SoundBufferLibrary(mc.m_91098_()).m_120202_(path).whenCompleteAsync((sound, error) -> {
            if (closed) return;
            context = ALC10.alcGetCurrentContext();
            if (error != null || context == 0) { failed = true; return; }
            buffer = sound.m_83802_().orElse(0);
            if (buffer == 0) { failed = true; return; }
            int bytesPerFrame = alGetBufferi(buffer, AL_CHANNELS) * alGetBufferi(buffer, AL_BITS) / 8;
            int rate = alGetBufferi(buffer, AL_FREQUENCY);
            source = alGenSources();
            if (source == 0 || bytesPerFrame <= 0 || rate <= 0) { failed = true; return; }
            duration = alGetBufferi(buffer, AL_SIZE) / (float) bytesPerFrame / rate;
            alSourcei(source, AL_BUFFER, buffer);
            alSourcei(source, AL_SOURCE_RELATIVE, AL_TRUE);
            alSourcef(source, AL_ROLLOFF_FACTOR, 0);
            updateVolume();
            if (playing) play();
        }, mc);
    }

    private boolean ready() {
        return !closed && !failed && source != 0 && context == ALC10.alcGetCurrentContext();
    }

    private void updateVolume() {
        alSourcef(source, AL_GAIN, Minecraft.m_91087_().f_91066_.m_92147_(SoundSource.VOICE));
    }

    private void play() {
        if (position >= duration) position = 0;
        alSourcef(source, AL_SEC_OFFSET, position);
        alSourcePlay(source);
    }

    void toggle() {
        if (closed || failed || dragging) return;
        playing = !playing;
        if (!ready()) return;
        if (playing) play();
        else {
            alSourcePause(source);
            position = alGetSourcef(source, AL_SEC_OFFSET);
        }
    }

    void seek(float fraction, boolean release) {
        if (!ready()) return;
        if (!dragging && playing) alSourcePause(source);
        dragging = !release;
        position = Math.max(0, Math.min(1, fraction)) * duration;
        if (!release) return;
        if (position >= duration) {
            alSourceStop(source);
            playing = false;
        } else if (playing) play();
        else alSourcef(source, AL_SEC_OFFSET, position);
    }

    void tick() {
        if (!ready() || !playing || dragging) return;
        updateVolume();
        if (alGetSourcei(source, AL_SOURCE_STATE) == AL_STOPPED) {
            playing = false;
            position = 0;
        } else position = alGetSourcef(source, AL_SEC_OFFSET);
    }

    boolean playing() { return playing && !failed; }
    boolean failed() { return failed; }
    float duration() { return duration; }
    float position() { return position; }

    void close() {
        closed = true;
        Minecraft.m_91087_().execute(() -> {
            if (context != 0 && context == ALC10.alcGetCurrentContext()) {
                if (source != 0) {
                    alSourceStop(source);
                    alDeleteSources(source);
                }
                if (buffer != 0) alDeleteBuffers(buffer);
            }
            source = buffer = 0;
            dragging = playing = false;
            position = duration = 0;
        });
    }
}
