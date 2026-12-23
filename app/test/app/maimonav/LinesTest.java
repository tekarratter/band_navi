package app.maimonav;

/** Band 9 arrows: every block must land within a tenth of a block of its column. */
public class LinesTest {
    public static void main(String[] args) {
        for (String way : new String[] {"left", "right", "straight", "uturn"}) {
            String[] cells = Turn.huaweiCells(way);
            String[] rows = Turn.huaweiPicture("X", cells).split("\\n");
            double worst = 0;
            for (int y = 0; y < cells.length; y++) {
                double x = 0;
                int column = 0;
                for (char sign : rows[y + 1].toCharArray()) {
                    if (sign == ' ') {
                        x += 16.3;
                        continue;
                    }
                    if (sign == '\u25E5' || sign == '\u25E4') {
                        int v = cells[y].indexOf('V');
                        worst = Math.max(worst, Math.abs(x - v * 68 + (sign == '\u25E5' ? 34 : -34)));
                        column = v + 1;
                        x += 68;
                        continue;
                    }
                    column = cells[y].indexOf('#', column);
                    worst = Math.max(worst, Math.abs(x - column * 68));
                    column++;
                    x += 68;
                }
            }
            System.out.println(way + " off by " + Math.round(worst) + " of 68");
            if (worst > 11) {
                throw new AssertionError(way);
            }
        }
        System.out.println("ALL PASSED");
    }
}
