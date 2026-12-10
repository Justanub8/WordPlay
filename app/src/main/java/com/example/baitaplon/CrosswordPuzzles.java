package com.example.baitaplon;

/**
 * Các ô chữ mini 5x5 làm sẵn. Mỗi ô chữ gồm 3 từ hàng ngang (hàng 1, 3, 5) và 3 từ hàng dọc
 * (cột 1, 3, 5); các ô ở hàng chẵn và cột chẵn (đếm từ 1) là ô đen.
 */
public final class CrosswordPuzzles {
    private CrosswordPuzzles() {}

    /** Một ô chữ: các từ đáp án và gợi ý tương ứng. */
    public static final class Puzzle {
        public final String[] across, acrossClues, down, downClues;

        Puzzle(String[] across, String[] acrossClues, String[] down, String[] downClues) {
            this.across = across;
            this.acrossClues = acrossClues;
            this.down = down;
            this.downClues = downClues;
        }

        /** Chữ đáp án tại ô (r, c), hoặc '#' nếu là ô đen. */
        public char solution(int r, int c) {
            if (r % 2 == 0) return across[r / 2].charAt(c);
            if (c % 2 == 0) return down[c / 2].charAt(r);
            return '#';
        }
    }

    private static Puzzle p(String[] a, String[] ac, String[] d, String[] dc) {
        return new Puzzle(a, ac, d, dc);
    }

    public static final Puzzle[] ALL = {
        p(new String[]{"EAGER", "THIRD", "RIDER"},
          new String[]{"Keen and enthusiastic", "Number three in order", "Person on a horse"},
          new String[]{"ENTER", "GRIND", "RADAR"},
          new String[]{"Come in", "Crush into powder", "Aircraft-tracking system"}),
        p(new String[]{"SHORE", "OUTER", "MONEY"},
          new String[]{"Where land meets the sea", "Opposite of inner", "Cash"},
          new String[]{"STORM", "OFTEN", "EARLY"},
          new String[]{"Thunder and lightning event", "Frequently", "Ahead of schedule"}),
        p(new String[]{"GROUP", "AFTER", "HORSE"},
          new String[]{"Collection of people", "Following", "Animal you can ride"},
          new String[]{"GRAPH", "OTTER", "PURSE"},
          new String[]{"Chart of data", "Playful river swimmer", "Small bag for money"}),
        p(new String[]{"AUDIO", "BOARD", "MAYOR"},
          new String[]{"Sound", "Get on a plane", "City leader"},
          new String[]{"ALBUM", "DIARY", "ORDER"},
          new String[]{"Collection of songs or photos", "Daily journal", "Command or sequence"}),
        p(new String[]{"COAST", "TOAST", "HOTEL"},
          new String[]{"Seaside", "Browned bread slice", "Place to stay overnight"},
          new String[]{"CATCH", "ADAPT", "TOTAL"},
          new String[]{"Grab a thrown ball", "Adjust to new conditions", "Sum"}),
        p(new String[]{"BIRTH", "INNER", "FLESH"},
          new String[]{"Start of life", "Inside", "Muscle and tissue"},
          new String[]{"BRIEF", "RANGE", "HARSH"},
          new String[]{"Short", "Chain of mountains", "Severe and rough"}),
        p(new String[]{"GLASS", "IDEAL", "ELDER"},
          new String[]{"Window material", "Perfect", "Older person"},
          new String[]{"GUIDE", "AHEAD", "SOLAR"},
          new String[]{"Lead the way", "In front", "Relating to the sun"}),
        p(new String[]{"SCENT", "ARGUE", "FLEET"},
          new String[]{"Smell", "Quarrel", "Group of ships"},
          new String[]{"SCARF", "EAGLE", "TREAT"},
          new String[]{"Neck wrap", "Bird of prey", "Something special and tasty"}),
    };
}
