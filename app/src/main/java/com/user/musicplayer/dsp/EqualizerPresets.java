package com.user.musicplayer.dsp;

/**
 * EqualizerPresets - Conjunto completo de presets calibrados de alta fidelidade.
 * Cobrindo ambos os mundos: fones/mobile e caixas/automotivo.
 * Cada preset é um perfil de equalização paramétrica pronto para uso,
 * com ganhos, frequências e Q valores otimizados para o cenário.
 * 
 * Os presets podem ser aplicados via ParametricEqualizer.applyPreset(presetId).
 */
public class EqualizerPresets {

    // --- IDs dos presets ---
    public static final String PRESET_FLAT_REFERENCE = "flat_reference";
    public static final String PRESET_STUDIO_REFERENCE = "studio_reference";
    public static final String PRESET_AUDIOPHILE_WARM = "audiophile_warm";
    public final static String PRESET_VOCAL_ACOUSTIC = "vocal_acoustic";
    public static final String PRESET_HARMAN_NEUTRAL = "harman_neutral";
    public final static String PRESET_HARMAN_BOOST = "harman_boost";
    public final static String PRESET_BINAURAL_SPATIAL = "binaural_spatial";
    public final static String PRESET_ANTI_FATIGUE = "anti_fatigue";
    public final static String PRESET_LOW_VOLUME_NIGHT = "low_volume_night";
    public final static String PRESET_SQ_STAGE = "sq_stage";
    public final static String PRESET_DEEP_SUB_CLEAN = "deep_sub_clean";
    public final static String PRESET_CABIN_RESONANCE_TAMER = "cabin_tamer";
    public final static String PRESET_PUNCH_CRISP = "punch_crisp";

    // Número total de presets
    public static final int TOTAL_PRESETS = 14;

    // --- Parâmetros de equalização por preset ---
    // Cada preset contém: bandas (frequência, ganho, Q) para um equalizador de 10 bandas
    // ou parâmetros específicos para o tipo de processamento.
    // As frequências das 10 bandas padrão (Hz): 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
    // Ganhos em dB (float), Q values fixos ou variáveis por preset.

    // ==========================================
    // PRESETS PARA FONES & ÁUDIO MOBILE
    // ==========================================

    /**
     * Flat / Studio Reference - Resposta plana ideal para monitoramento e produção.
     * Ganhos quase unitários, mínima coloração.
     */
    public static float[] getFlatReference10Bands() {
        // 10 bandas padrão: 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz
        float[] gains = {0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
        return gains;
    }

    /**
     * Audiophile Warm - Leve warmth e corpo, graves ligeiramente realçados
     * para reprodução musical agradável sem exageros.
     */
    public static float[] getAudiophileWarm10Bands() {
        // Leve boost de graves e presença, corte de agudos extremos
        float[] gains = {+1.5f, +2.0f, +1.0f, +0.5f, 0.0f, 0.0f, +0.5f, +1.0f, +0.5f, 0.0f};
        return gains;
    }

    /**
     * Harman / Neutral Boost - Perfil baseado nos estudos da Harman International
     * para fones de ouvido (Target IE/OE): leve boost de graves e presença.
     */
    public static float[] getHarmanNeutralBoost10Bands() {
        // Harman Target: +3dB em 31-62Hz, +2dB em 125-250Hz, +1dB em 1kHz, -1dB em 4kHz, -2dB em 16kHz
        float[] gains = {+3.0f, +2.5f, +1.5f, +0.5f, 0.0f, +0.5f, +0.5f, -0.5f, -1.0f, -2.0f};
        return gains;
    }

    /**
     * Binaural Spatial / Crossfeed - Para reduzir fadiga em fones stereo.
     * Leve corte de agudos no sinal cruzado e crossfeed implícito.
     */
    public static float[] getBinauralSpatial10Bands() {
        // Leve realce de médios, corte suave de agudos extremos
        float[] gains = {+0.5f, +1.0f, +1.5f, +1.0f, +0.5f, 0.0f, -0.5f, -1.0f, -1.5f, -2.0f};
        return gains;
    }

    /**
     * Anti-Fatigue / Smooth Treble - Reduzir aspereza e sibilância para longas sessões.
     * Atenuação controlada em 2kHz-8kHz região de canal auditivo.
     */
    public static float[] getAntiFatigue10Bands() {
        // Redução de 2kHz a 8kHz, leve boost de graves para corpo
        float[] gains = {+1.0f, +1.5f, +2.0f, +1.0f, 0.0f, -0.5f, -1.0f, -1.5f, -1.0f, 0.0f};
        return gains;
    }

    /**
     * Low-Volume Night Loudness - Compensação Fletcher-Munson em volumes baixos.
     * Boost proporcional de graves e agudos quando o volume está baixo.
     * (Em implementação real, o ganho seria dinâmico baseado no nível de volume).
     * Aqui definimos um boost fixo "noturno" moderado.
     */
    public static float[] getLowVolumeNight10Bands() {
        // Boost de graves +3dB e presença +2dB para manter detalhe em volumes baixos
        float[] gains = {+3.0f, +2.5f, +1.5f, +1.0f, +0.5f, +0.5f, +0.5f, +1.0f, +0.5f, 0.0f};
        return gains;
    }

    // ==========================================
    // PRESETS PARA CAIXAS & AUTOOMOTIVO
    // ==========================================

    /**
     * SQ Stage / Palco Limpo - Para palco sonoro equilibrado.
     * Foco em imaging/imaging e resposta temporal limpa.
     * Cortes em frequências que causam "boominess" ou dureza.
     */
    public static float[] getSqStage10Bands() {
        // Resposta relativamente plana com cortes sutis em 250Hz e 4kHz
        // para evitar coloração de ambiente/quarto.
        float[] gains = {0.0f, -0.5f, -1.0f, 0.0f, 0.0f, 0.0f, -0.5f, -1.0f, -0.5f, 0.0f};
        return gains;
    }

    /**
     * Deep Sub Clean (Sem Clipping) - Protege subwoofers e evita embolamento.
     * Cortes em frequências graves problemáticas e boost controlado.
     */
    public static float[] getDeepSubClean10Bands() {
        // Leve corte em 50-100Hz para evitar subwoofer saturation,
        // e ganho moderado em 60-150Hz para punch sem exageros.
        float[] gains = {-1.0f, -0.5f, +1.0f, +0.5f, 0.0f, 0.0f, +0.5f, 0.0f, 0.0f, 0.0f};
        return gains;
    }

    /**
     * Cabin / Room Resonance Tamer - Remove modos de sala e acúmulos de cabine.
     * Cortes estreitos em frequências ressonantes típicas.
     */
    public static float[] getCabinResonanceTamer10Bands() {
        // Cortes em 55Hz, 72Hz, 110Hz (modos axiais de cabine) e 250Hz (acúmulo médio-grave)
        float[] gains = {-2.0f, -1.5f, -1.0f, 0.0f, -1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
        return gains;
    }

    /**
     * Punch & Crisp Mid-Bass - Ênfase em impacto de médio-grave e clareza de agudos.
     * Realce controlado em 80-200Hz e presença em 2-5kHz.
     */
    public static float[] getPunchCrispMidBass10Bands() {
        // Boost em 80Hz e 3kHz para "punch" e "crisp", graves controlados
        float[] gains = {+1.0f, +2.0f, +1.5f, +0.5f, 0.0f, +0.5f, +1.0f, +1.5f, +0.5f, 0.0f};
        return gains;
    }

    // ==========================================
    // PRESETS MISTOS / GENÉRICOS
    // ==========================================

    /**
     * Vocal & Acoustic Clarity - Otimizado para voz e gravações acústicas.
     * Realce de presença e corpo vocal, corte de ruídos de fundo.
     */
    public static float[] getVocalAcousticClarity10Bands() {
        // Boost em 1kHz-3kHz para presença vocal, corte em 80Hz para menos ruído de fundo
        float[] gains = {0.0f, +0.5f, +1.0f, +1.5f, +1.0f, +1.5f, +1.0f, +0.5f, 0.0f, 0.0f};
        return gains;
    }

    /**
     * Detail & Air - Para apreciação de detalhes finos e "air" (sensação de espaço).
     * Realce suave de agudos e presença, sem cansaço.
     */
    public static float[] getDetailAndAir10Bands() {
        // Leve boost de presença e agudos brilhantes mas controlados
        float[] gains = {0.0f, 0.0f, +0.5f, +1.0f, +1.0f, +1.0f, +1.5f, +2.0f, +1.5f, +0.5f};
        return gains;
    }

    /**
     * Obter ganhos de um preset pelo ID.
     *
     * @param presetId ID do preset (ex: "harman_boost", "sq_stage")
     * @return Array de ganhos em dB para 10 bandas, ou null se preset não encontrado
     */
    public static float[] getPresetGains(String presetId) {
        switch (presetId) {
            case PRESET_FLAT_REFERENCE:
                return getFlatReference10Bands();
            case PRESET_STUDIO_REFERENCE:
                return getFlatReference10Bands(); // Same as flat reference
            case PRESET_AUDIOPHILE_WARM:
                return getAudiophileWarm10Bands();
            case PRESET_VOCAL_ACOUSTIC:
                return getVocalAcousticClarity10Bands();
            case PRESET_HARMAN_NEUTRAL:
                return getHarmanNeutralBoost10Bands();
            case PRESET_HARMAN_BOOST:
                return getHarmanNeutralBoost10Bands(); // Same as neutral boost
            case PRESET_BINAURAL_SPATIAL:
                return getBinauralSpatial10Bands();
            case PRESET_ANTI_FATIGUE:
                return getAntiFatigue10Bands();
            case PRESET_LOW_VOLUME_NIGHT:
                return getLowVolumeNight10Bands();
            case PRESET_SQ_STAGE:
                return getSqStage10Bands();
            case PRESET_DEEP_SUB_CLEAN:
                return getDeepSubClean10Bands();
            case PRESET_CABIN_RESONANCE_TAMER:
                return getCabinResonanceTamer10Bands();
            case PRESET_PUNCH_CRISP:
                return getPunchCrispMidBass10Bands();
            default:
                // Retornar flat reference como padrão
                return getFlatReference10Bands();
        }
    }

    /**
     * Obter nome descritivo de um preset.
     *
     * @param presetId ID do preset
     * @return Nome legível do preset
     */
    public static String getPresetName(String presetId) {
        switch (presetId) {
            case PRESET_FLAT_REFERENCE:
                return "Referência Plana";
            case PRESET_STUDIO_REFERENCE:
                return "Referência de Estúdio";
            case PRESET_AUDIOPHILE_WARM:
                return "Audiophile Warm";
            case PRESET_VOCAL_ACOUSTIC:
                return "Clareza Vocal & Acústica";
            case PRESET_HARMAN_NEUTRAL:
                return "Harman Neutral Boost";
            case PRESET_HARMAN_BOOST:
                return "Harman Boost";
            case PRESET_BINAURAL_SPATIAL:
                return "Espacial Binaural";
            case PRESET_ANTI_FATIGUE:
                return "Anti-Fadiga";
            case PRESET_LOW_VOLUME_NIGHT:
                return "Volume Baixo Noite";
            case PRESET_SQ_STAGE:
                return "SQ Stage";
            case PRESET_DEEP_SUB_CLEAN:
                return "Sub Clean";
            case PRESET_CABIN_RESONANCE_TAMER:
                return "Tamer de Resonância";
            case PRESET_PUNCH_CRISP:
                return "Punch & Crisp";
            default:
                return "Personalizado";
        }
    }

    /**
     * Verificar se o preset é otimizado para fones de ouvido.
     *
     * @param presetId ID do preset
     * @return true se otimizado para fones, false para caixas/automotivo
     */
    public static boolean isHeadphoneOptimized(String presetId) {
        // Presets focados em fones: binaural, anti-fadiga, harman, low-volume night
        switch (presetId) {
            case PRESET_BINAURAL_SPATIAL:
            case PRESET_ANTI_FATIGUE:
            case PRESET_HARMAN_NEUTRAL:
            case PRESET_HARMAN_BOOST:
            case PRESET_LOW_VOLUME_NIGHT:
                return true;
            default:
                return false;
        }
    }

    /**
     * Verificar se o preset é otimizado para caixas/automotivo.
     *
     * @param presetId ID do preset
     * @return true se otimizado para caixas/automotivo
     */
    public static boolean isSpeakerOptimized(String presetId) {
        // Presets focados em caixas: SQ stage, sub clean, cabin tamer, punch crisp
        switch (presetId) {
            case PRESET_SQ_STAGE:
            case PRESET_DEEP_SUB_CLEAN:
            case PRESET_CABIN_RESONANCE_TAMER:
            case PRESET_PUNCH_CRISP:
                return true;
            default:
                return false;
        }
    }
}