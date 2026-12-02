package com.user.musicplayer;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadataRetriever;
import android.media.audiofx.BassBoost;
import android.media.audiofx.DynamicsProcessing;
import android.media.audiofx.Equalizer;
import android.media.audiofx.PresetReverb;
import android.media.audiofx.Virtualizer;
import android.os.Build;

import java.util.Locale;

public class EqualizerManager {
    private static final String PREFS_NAME = "brs_eq_prefs";
    private static final String KEY_AUTO_MODE = "auto_mode";
    private static final String KEY_PRESET = "manual_preset";
    private static final String KEY_BASS_STRENGTH = "bass_strength";
    private static final String KEY_BAND_PREFIX = "band_";
    private static final String KEY_ATMOS_ENABLED = "atmos_enabled";
    private static final String KEY_ATMOS_MODE = "atmos_mode";
    private static final String KEY_ATMOS_VIRTUALIZER = "atmos_virtualizer";
    private static final String KEY_ANTI_CLIPPING = "anti_clipping";

    private static final short SAFE_MAX_BAND_MB = 900;
    private static final short SAFE_MIN_BAND_MB = -1200;

    public static final String[] PRESETS = {
            "Balanceado",
            "Rock / Metal",
            "Eletrônica / Bass",
            "Pop / Dance",
            "Acústico / Jazz",
            "Lo-Fi / Chill",
            "Vocal / Clareza",
            "Personalizado"
    };

    public static final String[] ATMOS_MODES = {
            "Música (Atmos)",
            "Cinema / Espacial",
            "Voz / Podcast",
            "Dinâmico"
    };

    private final SharedPreferences prefs;
    private Equalizer equalizer;
    private BassBoost bassBoost;
    private Virtualizer virtualizer;
    private PresetReverb presetReverb;
    private DynamicsProcessing dynamicsProcessing;

    private boolean autoMode;
    private boolean atmosEnabled;
    private String atmosMode;
    private short atmosVirtualizerStrength;
    private boolean antiClippingEnabled;
    private String activeProfileName = "Balanceado";
    private short minLevel = -1200;
    private short maxLevel = 900;
    private short numBands = 5;

    public EqualizerManager(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.autoMode = prefs.getBoolean(KEY_AUTO_MODE, true);
        this.atmosEnabled = prefs.getBoolean(KEY_ATMOS_ENABLED, true);
        this.atmosMode = prefs.getString(KEY_ATMOS_MODE, "Música (Atmos)");
        this.atmosVirtualizerStrength = (short) prefs.getInt(KEY_ATMOS_VIRTUALIZER, 650);
        this.antiClippingEnabled = prefs.getBoolean(KEY_ANTI_CLIPPING, true);
    }

    public void attachToSession(int audioSessionId, Song song) {
        release();
        try {
            equalizer = new Equalizer(0, audioSessionId);
            equalizer.setEnabled(true);
            numBands = equalizer.getNumberOfBands();
            short[] range = equalizer.getBandLevelRange();
            if (range != null && range.length == 2) {
                minLevel = (short) Math.max(range[0], SAFE_MIN_BAND_MB);
                maxLevel = (short) Math.min(range[1], SAFE_MAX_BAND_MB);
            }
        } catch (Exception e) {
            equalizer = null;
        }

        try {
            bassBoost = new BassBoost(0, audioSessionId);
            bassBoost.setEnabled(true);
        } catch (Exception e) {
            bassBoost = null;
        }

        try {
            virtualizer = new Virtualizer(0, audioSessionId);
            virtualizer.setEnabled(atmosEnabled);
        } catch (Exception e) {
            virtualizer = null;
        }

        try {
            presetReverb = new PresetReverb(0, audioSessionId);
            presetReverb.setEnabled(atmosEnabled);
        } catch (Exception e) {
            presetReverb = null;
        }

        initDynamicsProcessing(audioSessionId);

        if (autoMode) {
            analyzeAndApplyForSong(song);
        } else {
            String savedPreset = prefs.getString(KEY_PRESET, "Balanceado");
            if ("Personalizado".equals(savedPreset)) {
                applyCustomSavedBands();
            } else {
                applyPresetCurve(savedPreset);
            }
        }

        applyAtmosEffects();
    }

    private void initDynamicsProcessing(int audioSessionId) {
        if (Build.VERSION.SDK_INT < 28) {
            dynamicsProcessing = null;
            return;
        }
        try {
            DynamicsProcessing.Config.Builder builder = new DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    true, 4,
                    true, 4,
                    true, 4,
                    true
            );
            DynamicsProcessing.Config config = builder.build();
            dynamicsProcessing = new DynamicsProcessing(0, audioSessionId, config);
            dynamicsProcessing.setEnabled(true);
        } catch (Exception e) {
            dynamicsProcessing = null;
        }
    }

    public void analyzeAndApplyForSong(Song song) {
        if (song == null) {
            applyPresetCurve("Balanceado");
            return;
        }

        StringBuilder metaText = new StringBuilder();
        if (song.getTitle() != null) metaText.append(song.getTitle()).append(" ");
        if (song.getArtist() != null) metaText.append(song.getArtist()).append(" ");

        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            if (song.getPath() != null) {
                retriever.setDataSource(song.getPath());
                String genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE);
                String album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
                if (genre != null) metaText.append(genre).append(" ");
                if (album != null) metaText.append(album).append(" ");
            }
        } catch (Exception ignored) {
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }

        String text = metaText.toString().toLowerCase(Locale.ROOT);
        String detected = detectProfileFromText(text, song.getDurationMs());
        applyPresetCurve(detected);
    }

    private String detectProfileFromText(String text, long durationMs) {
        if (containsAny(text, "rock", "metal", "punk", "grunge", "hardcore", "guitar", "indie", "alt")) {
            return "Rock / Metal";
        }
        if (containsAny(text, "edm", "electro", "house", "techno", "trance", "dubstep", "trap",
                "hip hop", "hip-hop", "rap", "funk", "phonk", "bass", "remix", "dj", "beat")) {
            return "Eletrônica / Bass";
        }
        if (containsAny(text, "pop", "dance", "disco", "synth", "k-pop", "kpop", "hits")) {
            return "Pop / Dance";
        }
        if (containsAny(text, "acoustic", "acústico", "acustico", "folk", "mpb", "bossa",
                "jazz", "blues", "classical", "clássica", "classica", "piano", "violão", "violao", "samba")) {
            return "Acústico / Jazz";
        }
        if (containsAny(text, "lofi", "lo-fi", "chill", "ambient", "sleep", "study", "relax", "instrumental")) {
            return "Lo-Fi / Chill";
        }
        if (containsAny(text, "vocal", "podcast", "acapella", "speech", "spoken", "audiobook")) {
            return "Vocal / Clareza";
        }
        if (durationMs > 10 * 60 * 1000L) {
            return "Vocal / Clareza";
        }
        return "Balanceado";
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    public void applyPresetCurve(String presetName) {
        activeProfileName = presetName;
        // Curvas normalizadas de -1.0 a +1.0 para 5 faixas (Sub/Grave, Médio-Grave, Médio, Médio-Agudo, Agudo)
        float[] curve;
        short bassStrength;

        if ("Rock / Metal".equals(presetName)) {
            curve = new float[]{0.45f, 0.20f, -0.15f, 0.30f, 0.50f};
            bassStrength = 450;
        } else if ("Eletrônica / Bass".equals(presetName)) {
            curve = new float[]{0.75f, 0.45f, -0.10f, 0.25f, 0.55f};
            bassStrength = 750;
        } else if ("Pop / Dance".equals(presetName)) {
            curve = new float[]{0.30f, 0.15f, 0.20f, 0.35f, 0.30f};
            bassStrength = 350;
        } else if ("Acústico / Jazz".equals(presetName)) {
            curve = new float[]{0.15f, 0.25f, 0.30f, 0.20f, 0.10f};
            bassStrength = 200;
        } else if ("Lo-Fi / Chill".equals(presetName)) {
            curve = new float[]{0.40f, 0.25f, 0.05f, -0.20f, -0.35f};
            bassStrength = 400;
        } else if ("Vocal / Clareza".equals(presetName)) {
            curve = new float[]{-0.25f, 0.05f, 0.55f, 0.45f, 0.15f};
            bassStrength = 100;
        } else {
            // Balanceado
            curve = new float[]{0.15f, 0.05f, 0.0f, 0.10f, 0.15f};
            bassStrength = 200;
        }

        applyNormalizedCurve(curve);
        applyBassBoost(bassStrength);
    }

    private void applyNormalizedCurve(float[] curve) {
        if (equalizer == null) return;
        short[] rawLevels = new short[numBands];
        int positiveSum = 0;
        int positiveCount = 0;

        for (short i = 0; i < numBands; i++) {
            float ratio = (numBands > 1) ? (float) i / (numBands - 1) : 0f;
            int idx = Math.min(curve.length - 1, Math.round(ratio * (curve.length - 1)));
            float factor = curve[idx];
            short level = (short) (factor >= 0 ? factor * maxLevel : -factor * minLevel);
            rawLevels[i] = clampLevel(level);
            if (rawLevels[i] > 0) {
                positiveSum += rawLevels[i];
                positiveCount++;
            }
        }

        // Anti-clipping: reduz ganho proporcionalmente se a soma positiva for alta
        int headroomOffset = 0;
        if (antiClippingEnabled && positiveCount > 0) {
            int avgPositive = positiveSum / numBands;
            if (avgPositive > 250) {
                headroomOffset = Math.min(350, (avgPositive - 250) / 2);
            }
        }

        for (short i = 0; i < numBands; i++) {
            short safeLevel = clampLevel((short) (rawLevels[i] - headroomOffset));
            try {
                equalizer.setBandLevel(i, safeLevel);
            } catch (Exception ignored) {
            }
        }
        updateDynamicsLimiterAndHeadroom();
    }

    private void applyCustomSavedBands() {
        activeProfileName = "Personalizado";
        if (equalizer != null) {
            for (short i = 0; i < numBands; i++) {
                short saved = (short) prefs.getInt(KEY_BAND_PREFIX + i, 0);
                try {
                    equalizer.setBandLevel(i, clampLevel(saved));
                } catch (Exception ignored) {
                }
            }
        }
        short savedBass = (short) prefs.getInt(KEY_BASS_STRENGTH, 250);
        applyBassBoost(savedBass);
    }

    private void applyBassBoost(short strength) {
        if (bassBoost == null) return;
        try {
            if (bassStrengthSupported()) {
                int maxSafeBass = antiClippingEnabled ? 750 : 1000;
                short clamped = (short) Math.max(0, Math.min(maxSafeBass, strength));
                bassBoost.setStrength(clamped);
            }
        } catch (Exception ignored) {
        }
        updateDynamicsLimiterAndHeadroom();
    }

    private boolean bassStrengthSupported() {
        return bassBoost != null && bassBoost.getStrengthSupported();
    }

    private short clampLevel(short level) {
        if (level < minLevel) return minLevel;
        if (level > maxLevel) return maxLevel;
        return level;
    }

    public boolean isAutoMode() {
        return autoMode;
    }

    public void setAutoMode(boolean enabled, Song currentSong) {
        this.autoMode = enabled;
        prefs.edit().putBoolean(KEY_AUTO_MODE, enabled).apply();
        if (enabled) {
            analyzeAndApplyForSong(currentSong);
        } else {
            String savedPreset = prefs.getString(KEY_PRESET, "Balanceado");
            if ("Personalizado".equals(savedPreset)) {
                applyCustomSavedBands();
            } else {
                applyPresetCurve(savedPreset);
            }
        }
    }

    public void selectManualPreset(String presetName) {
        this.autoMode = false;
        prefs.edit()
                .putBoolean(KEY_AUTO_MODE, false)
                .putString(KEY_PRESET, presetName)
                .apply();
        if ("Personalizado".equals(presetName)) {
            applyCustomSavedBands();
        } else {
            applyPresetCurve(presetName);
            saveCurrentBandsAsCustom();
        }
    }

    private void saveCurrentBandsAsCustom() {
        if (equalizer == null) return;
        SharedPreferences.Editor editor = prefs.edit();
        for (short i = 0; i < numBands; i++) {
            try {
                editor.putInt(KEY_BAND_PREFIX + i, equalizer.getBandLevel(i));
            } catch (Exception ignored) {
            }
        }
        if (bassBoost != null) {
            try {
                editor.putInt(KEY_BASS_STRENGTH, bassBoost.getRoundedStrength());
            } catch (Exception ignored) {
            }
        }
        editor.apply();
    }

    public void setBandLevel(short band, short level) {
        this.autoMode = false;
        this.activeProfileName = "Personalizado";
        short clamped = clampLevel(level);
        if (equalizer != null) {
            try {
                equalizer.setBandLevel(band, clamped);
            } catch (Exception ignored) {
            }
        }
        updateDynamicsLimiterAndHeadroom();
        prefs.edit()
                .putBoolean(KEY_AUTO_MODE, false)
                .putString(KEY_PRESET, "Personalizado")
                .putInt(KEY_BAND_PREFIX + band, clamped)
                .apply();
    }

    public void setBassBoostStrength(short strength) {
        this.autoMode = false;
        this.activeProfileName = "Personalizado";
        short clamped = (short) Math.max(0, Math.min(1000, strength));
        applyBassBoost(clamped);
        prefs.edit()
                .putBoolean(KEY_AUTO_MODE, false)
                .putString(KEY_PRESET, "Personalizado")
                .putInt(KEY_BASS_STRENGTH, clamped)
                .apply();
    }

    public short getNumBands() {
        return numBands;
    }

    public short getMinLevel() {
        return minLevel;
    }

    public short getMaxLevel() {
        return maxLevel;
    }

    public short getBandLevel(short band) {
        if (equalizer != null) {
            try {
                return equalizer.getBandLevel(band);
            } catch (Exception ignored) {
            }
        }
        return (short) prefs.getInt(KEY_BAND_PREFIX + band, 0);
    }

    public String getBandFreqLabel(short band) {
        if (equalizer != null) {
            try {
                int milliHz = equalizer.getCenterFreq(band);
                int hz = milliHz / 1000;
                if (hz >= 1000) {
                    return String.format(Locale.ROOT, "%.1fkHz", hz / 1000.0f);
                }
                return hz + "Hz";
            } catch (Exception ignored) {
            }
        }
        String[] fallback = {"60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"};
        return band < fallback.length ? fallback[band] : ("B" + (band + 1));
    }

    public short getBassBoostStrength() {
        if (bassBoost != null) {
            try {
                return bassBoost.getRoundedStrength();
            } catch (Exception ignored) {
            }
        }
        return (short) prefs.getInt(KEY_BASS_STRENGTH, 200);
    }

    public String getActiveProfileName() {
        return activeProfileName;
    }

    public String getStatusLabel() {
        String eqPart = (autoMode ? "EQ Auto: " : "EQ Manual: ") + activeProfileName;
        if (atmosEnabled) {
            return eqPart + " | Atmos: " + atmosMode;
        }
        return eqPart;
    }

    public boolean isAtmosEnabled() {
        return atmosEnabled;
    }

    public void setAtmosEnabled(boolean enabled) {
        this.atmosEnabled = enabled;
        prefs.edit().putBoolean(KEY_ATMOS_ENABLED, enabled).apply();
        applyAtmosEffects();
    }

    public String getAtmosMode() {
        return atmosMode;
    }

    public void setAtmosMode(String mode) {
        this.atmosMode = mode != null ? mode : "Música (Atmos)";
        prefs.edit().putString(KEY_ATMOS_MODE, this.atmosMode).apply();
        applyAtmosEffects();
    }

    public short getAtmosVirtualizerStrength() {
        return atmosVirtualizerStrength;
    }

    public void setAtmosVirtualizerStrength(short strength) {
        this.atmosVirtualizerStrength = (short) Math.max(0, Math.min(1000, strength));
        prefs.edit().putInt(KEY_ATMOS_VIRTUALIZER, this.atmosVirtualizerStrength).apply();
        applyAtmosEffects();
    }

    public boolean isAntiClippingEnabled() {
        return antiClippingEnabled;
    }

    public void setAntiClippingEnabled(boolean enabled) {
        this.antiClippingEnabled = enabled;
        prefs.edit().putBoolean(KEY_ANTI_CLIPPING, enabled).apply();
        updateDynamicsLimiterAndHeadroom();
    }

    private void applyAtmosEffects() {
        if (virtualizer != null) {
            try {
                virtualizer.setEnabled(atmosEnabled);
                if (atmosEnabled && virtualizer.getStrengthSupported()) {
                    short targetStrength = atmosVirtualizerStrength;
                    if ("Cinema / Espacial".equals(atmosMode)) {
                        targetStrength = (short) Math.min(1000, Math.max(targetStrength, 800));
                    } else if ("Voz / Podcast".equals(atmosMode)) {
                        targetStrength = (short) Math.min(targetStrength, 350);
                    }
                    virtualizer.setStrength(targetStrength);
                }
            } catch (Exception ignored) {
            }
        }

        if (presetReverb != null) {
            try {
                presetReverb.setEnabled(atmosEnabled);
                if (atmosEnabled) {
                    if ("Cinema / Espacial".equals(atmosMode)) {
                        presetReverb.setPreset(PresetReverb.PRESET_MEDIUMHALL);
                    } else if ("Música (Atmos)".equals(atmosMode) || "Dinâmico".equals(atmosMode)) {
                        presetReverb.setPreset(PresetReverb.PRESET_SMALLROOM);
                    } else {
                        presetReverb.setPreset(PresetReverb.PRESET_NONE);
                    }
                }
            } catch (Exception ignored) {
            }
        }

        updateDynamicsLimiterAndHeadroom();
    }

    private void updateDynamicsLimiterAndHeadroom() {
        if (Build.VERSION.SDK_INT < 28 || dynamicsProcessing == null) return;
        try {
            float inputGainDb = 0.0f;
            if (antiClippingEnabled) {
                float avgPositiveDb = 0.0f;
                if (equalizer != null && numBands > 0) {
                    int sumPos = 0;
                    for (short i = 0; i < numBands; i++) {
                        short lvl = equalizer.getBandLevel(i);
                        if (lvl > 0) sumPos += lvl;
                    }
                    avgPositiveDb = (sumPos / (float) numBands) / 100.0f;
                }
                float bassPenalty = (getBassBoostStrength() / 1000.0f) * 1.5f;
                float atmosPenalty = atmosEnabled ? 1.0f : 0.0f;
                inputGainDb = -Math.min(5.0f, (avgPositiveDb * 0.45f) + bassPenalty + atmosPenalty);
            }
            dynamicsProcessing.setInputGainAllChannelsTo(inputGainDb);

            DynamicsProcessing.Limiter limiter = new DynamicsProcessing.Limiter(
                    true,
                    antiClippingEnabled,
                    0,
                    1.0f,
                    60.0f,
                    12.0f,
                    -1.2f,
                    0.0f
            );
            dynamicsProcessing.setLimiterAllChannelsTo(limiter);

            DynamicsProcessing.Mbc mbc = new DynamicsProcessing.Mbc(
                    true,
                    atmosEnabled,
                    4
            );
            if (atmosEnabled) {
                float[] cutoffs = {180f, 900f, 4000f, 16000f};
                float[] preGains = {1.2f, 0.4f, 0.8f, 1.4f};
                if ("Voz / Podcast".equals(atmosMode)) {
                    preGains = new float[]{-0.5f, 1.5f, 1.8f, 0.5f};
                } else if ("Cinema / Espacial".equals(atmosMode)) {
                    preGains = new float[]{1.8f, 0.2f, 1.0f, 1.8f};
                }
                for (int b = 0; b < 4; b++) {
                    DynamicsProcessing.MbcBand band = new DynamicsProcessing.MbcBand(
                            true,
                            cutoffs[b],
                            8.0f,
                            80.0f,
                            2.2f,
                            -18.0f,
                            4.0f,
                            -60.0f,
                            1.0f,
                            preGains[b],
                            0.0f
                    );
                    mbc.setBand(b, band);
                }
            }
            dynamicsProcessing.setMbcAllChannelsTo(mbc);
        } catch (Exception ignored) {
        }
    }

    public void release() {
        if (equalizer != null) {
            try {
                equalizer.release();
            } catch (Exception ignored) {
            }
            equalizer = null;
        }
        if (bassBoost != null) {
            try {
                bassBoost.release();
            } catch (Exception ignored) {
            }
            bassBoost = null;
        }
        if (virtualizer != null) {
            try {
                virtualizer.release();
            } catch (Exception ignored) {
            }
            virtualizer = null;
        }
        if (presetReverb != null) {
            try {
                presetReverb.release();
            } catch (Exception ignored) {
            }
            presetReverb = null;
        }
        if (dynamicsProcessing != null) {
            try {
                dynamicsProcessing.release();
            } catch (Exception ignored) {
            }
            dynamicsProcessing = null;
        }
    }
}
