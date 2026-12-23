package app.maimonav;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * The words for the Maimo Watch R and the Gear Fit work well and must stay as they are while other
 * devices are added. Compares them with keep.txt; "write" as second argument makes that file.
 */
public class KeepTest {
    public static void main(String[] a) throws Exception {
        StringBuilder out = new StringBuilder();
        String[] kinds = {"left", "right", "straight", "uturn", Turn.ARRIVED, Turn.UNKNOWN};
        String[] streets = {"Lê Lợi", "Nguyễn Trường Tộ", "Cách Mạng Tháng Tám", "Đường Nguyễn Thị Minh Khai", ""};
        for (String k : kinds) {
            for (String far : new String[] {"150 m", "1,2 km", ""}) {
                for (String s : streets) {
                    out.append(k).append('|').append(far).append('|').append(s)
                            .append("\n maimo ").append(Turn.title(k, far, s))
                            .append(" / ").append(Turn.text(far, Turn.sentence(k, far, s), ""))
                            .append("\n gear ").append(Turn.gearTitle(k, far, s))
                            .append("\n tall ").append(Turn.gearTallTitle(k, far, s).replace("\n", "~"))
                            .append('\n');
                }
            }
        }
        Path file = Paths.get(a[0]);
        if (a.length > 1) {
            Files.write(file, out.toString().getBytes(StandardCharsets.UTF_8));
        }
        String kept = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (!kept.equals(out.toString())) {
            throw new AssertionError("the words for the Watch R or the Gear Fit changed");
        }
        System.out.println("KEPT " + kinds.length * 3 * streets.length + " cards");
    }
}