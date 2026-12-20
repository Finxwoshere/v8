package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/** Sound effects. Accepts both SoundEvent and RegistryEntry<SoundEvent> constants (1.21 uses both kinds). */
public final class Sfx {
    private static final class Note {
        final long due; final Object snd; final float vol, pitch;
        Note(long due, Object snd, float vol, float pitch) { this.due = due; this.snd = snd; this.vol = vol; this.pitch = pitch; }
    }

    private static final List<Note> QUEUE = new ArrayList<>();

    private Sfx() {}

    private static SoundEvent event(Object o) {
        if (o instanceof SoundEvent s) return s;
        if (o instanceof RegistryEntry<?> r && r.value() instanceof SoundEvent s2) return s2;
        return null;
    }

    /** Semitone offset -> pitch multiplier. */
    public static float semi(int n) { return (float) Math.pow(2.0, n / 12.0); }

    public static void play(Object sound, float vol, float pitch) {
        if (!Config.I.sfxEnabled) return;
        SoundEvent ev = event(sound);
        if (ev == null) return;
        float v = vol * Config.I.sfxVolume / 100f;
        if (v <= 0.001f) return;
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(ev, pitch, v));
    }

    public static void later(int ms, Object sound, float vol, float pitch) {
        if (ms <= 0) { play(sound, vol, pitch); return; }
        QUEUE.add(new Note(System.nanoTime() + ms * 1_000_000L, sound, vol, pitch));
    }

    /** Fire scheduled notes (call every frame and every tick). */
    public static void pump() {
        if (QUEUE.isEmpty()) return;
        long now = System.nanoTime();
        for (int i = 0; i < QUEUE.size(); i++) {
            Note n = QUEUE.get(i);
            if (n.due <= now) {
                QUEUE.remove(i--);
                play(n.snd, n.vol, n.pitch);
            }
        }
    }

    // ------------------------------------------------------------ UI sounds
    public static void toggle(boolean on) {
        if (!Config.I.sfxToggle) return;
        if (on) {
            play(SoundEvents.UI_BUTTON_CLICK, 0.5f, 1.5f);
            later(60, SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 0.55f, semi(4));
            later(120, SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 0.55f, semi(9));
        } else {
            play(SoundEvents.UI_BUTTON_CLICK, 0.5f, 0.85f);
            later(60, SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 0.5f, semi(2));
            later(120, SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 0.45f, semi(-3));
        }
    }

    public static void click() {
        if (Config.I.sfxMenu) play(SoundEvents.UI_BUTTON_CLICK, 0.35f, 1.25f);
    }

    public static void open() {
        if (!Config.I.sfxMenu) return;
        play(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 1.4f);
        later(70, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.4f, 1.9f);
    }

    public static void bound() {
        play(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
        later(80, SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 0.5f, semi(7));
    }

    // ------------------------------------------------------------ payment jingles (tier 0..4)
    public static void payment(int tier) {
        if (!Config.I.sfxPay) return;
        switch (tier) {
            case 0 -> {
                play(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, semi(0));
                later(70, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, semi(4));
            }
            case 1 -> { // coin run
                int[] n = {0, 4, 7, 12};
                for (int i = 0; i < n.length; i++) later(i * 70, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, semi(n[i]));
                later(300, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.6f);
            }
            case 2 -> { // bell arpeggio + level up
                play(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.7f, 1.1f);
                int[] n = {0, 4, 7, 12, 16};
                for (int i = 0; i < n.length; i++) later(120 + i * 90, SoundEvents.BLOCK_NOTE_BLOCK_BELL, 0.9f, semi(n[i] - 4));
                later(600, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.8f);
            }
            case 3 -> { // fanfare
                play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.0f);
                play(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f, 1.0f);
                int[] chord = {0, 4, 7};
                for (int c : chord) later(80, SoundEvents.BLOCK_NOTE_BLOCK_PLING, 0.8f, semi(c - 2));
                int[] run = {12, 16, 19, 24, 28};
                for (int i = 0; i < run.length; i++) later(350 + i * 80, SoundEvents.BLOCK_NOTE_BLOCK_BELL, 0.9f, semi(run[i] - 12));
                for (int i = 0; i < 4; i++) later(300 + i * 140, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.8f, 1f + i * 0.08f);
            }
            default -> { // legendary
                play(SoundEvents.ITEM_TOTEM_USE, 0.7f, 1.0f);
                play(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.0f, 0.9f);
                later(150, SoundEvents.BLOCK_BEACON_ACTIVATE, 0.9f, 1.2f);
                later(250, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.0f);
                int[] run = {0, 4, 7, 12, 16, 19, 24, 28, 31, 36};
                for (int i = 0; i < run.length; i++) {
                    later(400 + i * 85, SoundEvents.BLOCK_NOTE_BLOCK_BELL, 0.9f, semi(run[i] - 12));
                    later(400 + i * 85, SoundEvents.BLOCK_NOTE_BLOCK_PLING, 0.5f, semi(run[i] - 12));
                }
                for (int i = 0; i < 6; i++) {
                    later(500 + i * 220, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.7f, 0.9f + (i % 3) * 0.15f);
                    later(560 + i * 220, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.9f, 1f + (i % 4) * 0.1f);
                }
                later(1500, SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0f, 0.9f);
            }
        }
    }

    public static void newBid() {
        if (!Config.I.sfxPay) return;
        play(SoundEvents.BLOCK_NOTE_BLOCK_BELL, 0.9f, semi(7));
        later(90, SoundEvents.BLOCK_NOTE_BLOCK_BELL, 0.9f, semi(12));
        later(180, SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 0.7f, semi(16));
    }

    public static void auctionEnd(boolean sold) {
        if (!Config.I.sfxPay) return;
        if (sold) {
            play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
            int[] n = {0, 4, 7, 12, 16, 19};
            for (int i = 0; i < n.length; i++) later(200 + i * 90, SoundEvents.BLOCK_NOTE_BLOCK_BELL, 0.9f, semi(n[i] - 6));
        } else {
            play(SoundEvents.BLOCK_NOTE_BLOCK_BASS, 0.9f, semi(-4));
            later(160, SoundEvents.BLOCK_NOTE_BLOCK_BASS, 0.9f, semi(-8));
        }
    }
}
