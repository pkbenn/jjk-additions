package com.jacob.jjk.shadows;

/** Every Ten Shadows shikigami, as tracked on the sorcerer (tamed / lost bits by ordinal). */
public enum Shiki {
    //           id                      name                          upkeep CE/s  can be lost
    DOG_WHITE("divine_dog_white", "Divine Dog: White", 1.5f, true),
    DOG_BLACK("divine_dog_black", "Divine Dog: Black", 1.5f, true),
    TOTALITY("divine_dog_totality", "Divine Dog: Totality", 4f, true),
    NUE("nue", "Nue", 3f, true),
    TOAD("toad", "Toad", 2f, true),
    RABBITS("rabbit_escape", "Rabbit Escape", 4f, false),
    MAHORAGA("mahoraga", "Mahoraga", 8f, true);

    public final String id, displayName;
    public final float upkeep;
    public final boolean losable;

    Shiki(String id, String displayName, float upkeep, boolean losable) {
        this.id = id;
        this.displayName = displayName;
        this.upkeep = upkeep;
        this.losable = losable;
    }

    public int bit() {
        return 1 << ordinal();
    }

    /** What the G key cycles through. Divine Dogs is one choice: the pair, or Totality once it exists. */
    public enum Slot {
        DIVINE_DOGS("Divine Dogs", 0),
        NUE("Nue", 2),
        TOAD("Toad", 1),
        RABBITS("Rabbit Escape", 2),
        MAHORAGA("Mahoraga", 2);

        public final String displayName;
        /** Sorcerer grade needed to attempt its taming ritual (index into Grades.NAMES: 0 = Grade 4). */
        public final int minGrade;

        Slot(String displayName, int minGrade) {
            this.displayName = displayName;
            this.minGrade = minGrade;
        }

        public static Slot byId(int id) {
            Slot[] all = values();
            return all[Math.floorMod(id, all.length)];
        }
    }
}
