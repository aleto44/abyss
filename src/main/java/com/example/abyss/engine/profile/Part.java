package com.example.abyss.engine.profile;

/**
 * The parts a frame's time is told apart by. The game says where one begins ({@link #begins}), which ends the one before it, and
 * {@link FrameLog} adds them up, for the main thread and for the graphics card. In play nobody measures, and the call costs one comparison.
 */
public enum Part {

    /** Whatever no other part covers. */
    OTHER("the rest"),
    BODIES("bodies and powers"),
    PLAY("play"),
    SOUND("sound"),
    CAMERA("camera"),
    LIFE("people and animals"),
    HANDS("hands"),
    EDITS("water and growth"),
    STREAM_NEAR("chunks: streaming"),
    STREAM_FAR("distant: streaming"),
    UPLOAD_NEAR("chunks: uploads"),
    UPLOAD_FAR("distant: uploads"),
    SHADOW_NEAR("shadows: chunks"),
    SHADOW_LIFE("shadows: models and figures"),
    SHADOW_FAR("shadows: distant"),
    SHADOW_LAMPS("shadows: from lamps"),
    LIGHTS("lamps and lights"),
    SKY("sky"),
    CULL("what is in view"),
    NEAR("chunks"),
    MODELS("models and rafts"),
    FAR("distant"),
    FIGURES("figures"),
    FADES("fades and debris"),
    PLANTS("plants"),
    SEA("sea"),
    WATER("water"),
    MIST("falls, spray and steam"),
    PAPER("sheets"),
    BLOOM("bloom"),
    PICTURE("tone curve"),
    HUD("hud"),
    /** Handing the frame over and the window's messages; with vsync, the wait as well. */
    SWAP("swap"),
    /** What a run that measures the graphics card gives it to do first ({@link GpuParts}). */
    BALLAST("ballast");

    static final Part[] ALL = values();

    final String label;
    /** Who is told, or null. Only the main thread reads or writes it. */
    private static FrameLog log;

    Part(String label) {
        this.label = label;
    }

    /** This part begins here. Main thread only. */
    public void begins() {
        FrameLog l = log;
        if (l != null) {
            l.part(this);
        }
    }

    static void tell(FrameLog l) {
        log = l;
    }
}
