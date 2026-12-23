package app.maimonav;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure logic (no Android classes, so it can be tested on a PC): direction, distance, when to send. */
final class Turn {
    /** Used when the direction is not recognised: never guess one. */
    static final String UNKNOWN = "";
    static final String ARRIVED = "arrived";
    /** The next thing on the way is the destination itself. */
    static final String APPROACH = "approach";
    private static final String ARRIVED_TITLE = "Đích đến";
    private static final String LOOK_AT_MAP = "Xem bản đồ";
    private static final String TOWARDS = "về hướng ";

    private static final Pattern DISTANCE =
            Pattern.compile("(\\d[\\d.,]*)\\s*(km|m|mi|ft)\\b", Pattern.CASE_INSENSITIVE);
    /**
     * The two reminders are 200 m and 50 m. No step close to them: a watch that buzzed less than
     * about 5 seconds ago stays quiet, so 100 m would swallow the buzz at 50 m.
     */
    private static final int[] STEPS = {1000, 200, 50};

    private Turn() {}

    /** Direction from the words, or null when they do not say. */
    static String fromText(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        // Maps says "Bạn đã đến", "Đã đến nơi"; "Đến nơi lúc 10:42" is only the expected time.
        if (t.contains("đã đến") || t.contains("arrived")) {
            return ARRIVED;
        }
        if (t.contains("vòng xuyến") || t.contains("roundabout")) {
            return UNKNOWN;
        }
        if (t.contains("quay đầu") || t.contains("u-turn")) {
            return "uturn";
        }
        if (t.matches(".*(rẽ|chếch|ngoặt|đi về bên) (sang |hẳn )?trái.*")
                || t.matches(".*(turn|slight|sharp|keep) left.*")) {
            return "left";
        }
        if (t.matches(".*(rẽ|chếch|ngoặt|đi về bên) (sang |hẳn )?phải.*")
                || t.matches(".*(turn|slight|sharp|keep) right.*")) {
            return "right";
        }
        if (t.contains("điểm đến") || t.contains("đích đến") || t.contains("destination")) {
            return APPROACH;
        }
        if (t.contains("đi thẳng") || t.contains("go straight") || t.contains("continue straight")) {
            return "straight";
        }
        return null;
    }

    /**
     * Direction from Maps' arrow bitmap. The stem always starts at the bottom, so where it stands
     * inside the drawing tells the side: at the left edge for a right turn, in the middle for
     * straight on. A U-turn also has ink low down on the far side, where its head points down.
     */
    static String fromIcon(int[] argb, int w, int h) {
        boolean[] ink = ink(argb, w, h);
        int x0 = w, x1 = -1, y0 = h, y1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (ink[y * w + x]) {
                    x0 = Math.min(x0, x);
                    x1 = Math.max(x1, x);
                    y0 = Math.min(y0, y);
                    y1 = Math.max(y1, y);
                }
            }
        }
        int bw = x1 - x0 + 1, bh = y1 - y0 + 1;
        if (x1 < 0 || bw < w / 8 || bh < h / 4) {
            return UNKNOWN;
        }
        long sum = 0, n = 0;
        for (int y = y1 - bh / 8; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (ink[y * w + x]) {
                    sum += x - x0;
                    n++;
                }
            }
        }
        double base = (double) sum / n / bw;
        if (base > 0.4 && base < 0.6) {
            return "straight";
        }
        boolean stemLeft = base <= 0.4;
        int from = stemLeft ? x0 + bw * 2 / 3 : x0, to = stemLeft ? x1 : x0 + bw / 3;
        int low = 0, cells = 0;
        for (int y = y0 + bh * 6 / 10; y <= y1; y++) {
            for (int x = from; x <= to; x++) {
                cells++;
                if (ink[y * w + x]) {
                    low++;
                }
            }
        }
        if (low > cells * 0.08) {
            return "uturn";
        }
        return stemLeft ? "right" : "left";
    }

    /** Opaque pixels, or on a filled background the pixels that stand out from the corner colour. */
    static boolean[] ink(int[] argb, int w, int h) {
        boolean clear = (argb[0] >>> 24) < 128;
        int bg = luma(argb[0]);
        boolean[] out = new boolean[w * h];
        for (int i = 0; i < out.length; i++) {
            out[i] = (argb[i] >>> 24) >= 160 && (clear || Math.abs(luma(argb[i]) - bg) > 80);
        }
        return out;
    }

    private static int luma(int c) {
        return (((c >> 16) & 255) * 3 + ((c >> 8) & 255) * 6 + (c & 255)) / 10;
    }

    /** Metres, or -1 when the text holds no distance. Accepts "150 m", "1,2 km", "1.653 km", "0.3 mi". */
    static double metres(String s) {
        Matcher m = DISTANCE.matcher(s);
        if (!m.find()) {
            return -1;
        }
        // A separator followed by exactly three digits groups thousands, any other is a decimal.
        String num = m.group(1).replaceAll("[.,](?=\\d{3}(\\D|$))", "").replace(',', '.');
        double v;
        try {
            v = Double.parseDouble(num);
        } catch (NumberFormatException e) {
            return -1;
        }
        switch (m.group(2).toLowerCase(Locale.ROOT)) {
            case "km":
                return v * 1000;
            case "mi":
                return v * 1609.34;
            case "ft":
                return v * 0.3048;
            default:
                return v;
        }
    }

    /** Number of distance steps already passed; the watch is only told again when this grows. */
    static int stage(double metres) {
        int n = 0;
        for (int step : STEPS) {
            if (metres >= 0 && metres <= step) {
                n++;
            }
        }
        return n;
    }

    /**
     * Whether no turn is left: the whole trip ends where this instruction does. Only for icons that
     * are not a turn, as a turn may be just before the end. trip as "1 phút · 550 m · Dự kiến 23:40".
     */
    static boolean lastLeg(String direction, String distance, String trip) {
        String[] parts = trip.split("\\s*·\\s*");
        double next = metres(distance), rest = parts.length == 3 ? metres(parts[1]) : -1;
        return (direction.equals("straight") || direction.equals(UNKNOWN))
                && next > 0 && next <= 1000 && rest > 0 && rest <= next + 10;
    }

    /** Maps leaves the distance empty, or says 0, until the first real instruction. */
    private static boolean hasDistance(String distance) {
        return !distance.isEmpty() && metres(distance) != 0;
    }

    /** Never empty when there is a street: Maimo drops cards without a title. */
    static String title(String direction, String distance, String street) {
        if (direction.equals(ARRIVED)) {
            return "ĐÍCH ĐẾN";
        }
        boolean far = hasDistance(distance);
        // The watch has glyphs for left and right only, so the others are words.
        String lead = direction.equals("left") ? "\u2B05\u2B05\u2B05"
                : direction.equals("right") ? "\u27A1\u27A1\u27A1"
                : !far ? "" : direction.equals("straight") ? "ĐI THẲNG"
                : direction.equals("uturn") ? "QUAY ĐẦU" : direction.equals(APPROACH) ? "ĐÍCH ĐẾN" : "XEM BẢN ĐỒ";
        return (lead + " " + (far ? distance : street)).trim();
    }

    /**
     * For the Huawei Band 9. From a photo: it draws ◀ ▶ ▲ ← → ↑ █, and leaves out ⬅ ➡ ⬆ ↩, the other
     * bent arrows and emoji, so a U-turn is in words.
     */
    static String huaweiTitle(String direction, String distance) {
        if (direction.equals(ARRIVED)) {
            return ARRIVED_TITLE;
        }
        String arrow = direction.equals("left") ? "\u25C0\u25C0\u25C0"
                : direction.equals("right") ? "\u25B6\u25B6\u25B6"
                : direction.equals("straight") ? "\u25B2" : "";
        if (!arrow.isEmpty() && hasDistance(distance)) {
            return arrow + " " + distance;
        }
        String lead = direction.equals("left") ? "Rẽ trái" : direction.equals("right") ? "Rẽ phải"
                : direction.equals("straight") ? "Đi thẳng" : direction.equals("uturn") ? "Quay đầu"
                : direction.equals(APPROACH) ? ARRIVED_TITLE
                : "Xem bản đồ";
        return hasDistance(distance) ? lead + " · " + distance : lead;
    }

    /** The turn in words under the arrows; only the street where the title already has the words. */
    static String huaweiBody(String direction, String distance, String street) {
        return direction.equals("uturn") || direction.equals(UNKNOWN) ? road(street)
                : sentence(direction, distance, street);
    }

    /** A plain line with a head for the Band 9, at most 7 cells wide, one string per row; null for directions without one. */
    static String[] huaweiCells(String direction) {
        switch (direction) {
            case "left":
                return new String[] {"..#....", ".##....", "#######", ".##....", "..#...."};
            case "right":
                return new String[] {"....#..", "....##.", "#######", "....##.", "....#.."};
            case "straight":
                return new String[] {"...#...", "..###..", ".#####.", "...#...", "...#..."};
            case "uturn":
                return new String[] {".####", ".#..#", ".#..#", ".V..#", "....#"};
            default:
                return null;
        }
    }

    /** Measured on a photo of the band: a block is as wide as this many spaces. */
    private static final double SPACES = 68 / 16.3;

    /**
     * The street first, as the band's list shows two rows only, then the arrow. The pop-up of a new
     * card shows at least eight rows, keeps leading spaces and leaves hardly a gap between blocks.
     */
    static String huaweiDrawn(String direction, String distance, String street) {
        String[] cells = huaweiCells(direction);
        return cells == null ? huaweiBody(direction, distance, street) : huaweiPicture(street, cells);
    }

    /** All of these are as wide as a block: # full, = lower half, | left half, and arrow heads. */
    private static final String CELLS = "#=|^<>";
    private static final String GLYPHS = "\u2588\u2584\u258C\u25B2\u25C0\u25B6";

    static String huaweiPicture(String street, String[] cells) {
        StringBuilder out = new StringBuilder(road(street));
        for (String row : cells) {
            if (out.length() > 0) {
                out.append('\n');
            }
            // Where the row has come to, in spaces, so that rounding does not add up.
            double at = 0;
            for (int i = 0; i < row.length(); i++) {
                if (row.charAt(i) == 'V') {
                    // A head pointing down: two corner triangles, half a cell to either side.
                    for (; at < (i - 0.5) * SPACES - 0.5; at++) {
                        out.append(' ');
                    }
                    out.append("\u25E5\u25E4");
                    at += 2 * SPACES;
                    continue;
                }
                int glyph = CELLS.indexOf(row.charAt(i));
                if (glyph >= 0) {
                    for (; at < i * SPACES - 0.5; at++) {
                        out.append(' ');
                    }
                    out.append(GLYPHS.charAt(glyph));
                    at += SPACES;
                }
            }
        }
        return out.toString();
    }

    /** The instruction in words for Maimo, whose cards carry no picture: "Rẽ phải vào Lê Lợi". */
    static String sentence(String direction, String distance, String street) {
        if (direction.equals(ARRIVED)) {
            return street.toLowerCase(Locale.ROOT).contains("đã đến") ? street : "Đã đến " + street;
        }
        // Without a distance the street already is the title; a full instruction needs no verb added.
        if (!hasDistance(distance) || fromText(street) != null) {
            return street;
        }
        boolean towards = street.startsWith(TOWARDS);
        switch (direction) {
            case "left":
                return "Rẽ trái " + (towards ? street : "vào " + street);
            case "right":
                return "Rẽ phải " + (towards ? street : "vào " + street);
            case "straight":
                return towards ? "Đi " + street : "Theo " + asRoad(street);
            case "uturn":
                return towards ? "Quay đầu " + street : "Trên " + asRoad(street);
            case APPROACH:
                return "Sắp đến " + road(street);
            default:
                return street;
        }
    }

    private static String asRoad(String street) {
        return street.matches("(?iu)(đường|đại lộ|quốc lộ|xa lộ|tỉnh lộ|hẻm|ngõ|cầu|hầm|phố|ql|tl|đt|ct)[ .\\d].*")
                ? street : "đường " + street;
    }

    /** Characters the Gear Fit fits on the title line before it cuts the rest off. */
    private static final int GEAR_LINE = 19;

    /** The Gear Fit shows one line under the arrow: distance and street, without "towards". */
    static String gearTitle(String direction, String distance, String street) {
        if (direction.equals(ARRIVED)) {
            return ARRIVED_TITLE;
        }
        if (direction.equals(UNKNOWN) && hasDistance(distance)) {
            return distance + " - " + LOOK_AT_MAP;
        }
        if (direction.equals(APPROACH) && hasDistance(distance)) {
            return distance + " - " + ARRIVED_TITLE;
        }
        String road = street.startsWith(TOWARDS) ? street.substring(TOWARDS.length()) : street;
        String before = hasDistance(distance) ? distance + " - " : "";
        return before + shorten(road, GEAR_LINE - before.length());
    }

    /**
     * Width of a line on the upright Gear Fit, in thousandths of the font size; it splits wider
     * words. From photos: "Trường" (3200) fits, "Nguyễn" and "C.Mạng" (about 3400) do not.
     */
    private static final int TALL_LINE = 3250;
    /** Lines left for the street under the distance: the band showed five in all. */
    private static final int TALL_LINES = 4;

    /** For the upright Gear Fit, which wraps at spaces: whole words, and no dash taking up a line. */
    static String gearTallTitle(String direction, String distance, String street) {
        if (direction.equals(ARRIVED)) {
            return ARRIVED_TITLE;
        }
        if (direction.equals(UNKNOWN) && hasDistance(distance)) {
            return distance + " " + LOOK_AT_MAP;
        }
        if (direction.equals(APPROACH) && hasDistance(distance)) {
            return distance + " " + ARRIVED_TITLE;
        }
        String road = street.startsWith(TOWARDS) ? street.substring(TOWARDS.length()) : street;
        if (road.startsWith("Đường ")) {
            road = road.substring("Đường ".length());
        }
        String[] words = road.split(" ");
        // The band would split a word this wide: "Nguyễn" becomes "Ng.", "Thường" "Th.".
        for (int i = 0; i < words.length - 1; i++) {
            if (width(words[i]) > TALL_LINE) {
                words[i] = words[i].replaceFirst("(?iu)^([bcdđghklmnpqrstvx]+)\\p{L}+$", "$1.");
            }
        }
        String best = String.join(" ", words);
        for (int i = 0; i < words.length - 1 && tallLines(best) > TALL_LINES; i++) {
            if (!words[i].isEmpty() && !Character.isDigit(words[i].charAt(0))) {
                words[i] = words[i].charAt(0) + ".";
            }
            String shorter = String.join(" ", words).replaceAll("\\. ", ".");
            if (tallLines(shorter) < tallLines(best)) {
                best = shorter;
            }
        }
        return hasDistance(distance) ? distance + " " + best : best;
    }

    /** The street without "towards". */
    static String road(String street) {
        return street.startsWith(TOWARDS) ? street.substring(TOWARDS.length()) : street;
    }

    private static int tallLines(String s) {
        int lines = 0;
        int used = TALL_LINE;
        for (String word : s.split(" ")) {
            int width = width(word);
            if (used + 250 + width <= TALL_LINE) {
                used += 250 + width;
            } else {
                lines += Math.max(1, (width + TALL_LINE - 1) / TALL_LINE);
                used = Math.min(width, TALL_LINE);
            }
        }
        return lines;
    }

    /** Rough width in thousandths of the font size; accents add nothing. */
    private static int width(String word) {
        int sum = 0;
        for (char c : Normalizer.normalize(word, Normalizer.Form.NFD).toCharArray()) {
            if (Character.getType(c) == Character.NON_SPACING_MARK) {
                continue;
            }
            sum += "MWmw".indexOf(c) >= 0 ? 870
                    : "iljI.,'".indexOf(c) >= 0 ? 250
                    : "rtf-/".indexOf(c) >= 0 ? 340
                    : Character.isUpperCase(c) ? 660 : 550;
        }
        return sum;
    }

    /**
     * Turns leading words into initials until the name fits, as street signs do: the last words tell
     * streets apart. Numbers stay whole, and so does the last word.
     */
    private static String shorten(String road, int room) {
        if (road.length() > room && road.startsWith("Đường ")) {
            road = road.substring("Đường ".length());
        }
        String[] words = road.split(" ");
        for (int i = 0; i < words.length - 1 && road.length() > room; i++) {
            if (!words[i].isEmpty() && !Character.isDigit(words[i].charAt(0))) {
                words[i] = words[i].charAt(0) + ".";
            }
            road = String.join(" ", words).replaceAll("\\. ", ".");
        }
        return road;
    }

    /** The street, then the distance left from Maps' "time, distance, arrival". No clock: the watch prints its own. */
    static String text(String distance, String street, String trip) {
        String[] parts = trip.split("\\s*·\\s*");
        String rest = parts.length == 3 ? "Còn " + parts[1] + " · " + parts[0] : "";
        if (!hasDistance(distance)) {
            return rest.isEmpty() ? street : rest;
        }
        return rest.isEmpty() ? street : street + "\n" + rest;
    }
}