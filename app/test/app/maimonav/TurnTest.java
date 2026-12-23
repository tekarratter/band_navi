package app.maimonav;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Plain-Java checks for Turn. Usage: java app.maimonav.TurnTest <folder with the built icons> */
public class TurnTest {
    private static int failed;

    public static void main(String[] args) throws Exception {
        for (String d : new String[] {"left", "right", "straight", "uturn"}) {
            BufferedImage src = ImageIO.read(new File(args[0], d + "/res/drawable-xxhdpi/icon.png"));
            check("icon " + d, d, classify(src));
            check("transparent icon " + d, d, classify(whiteOnClear(src)));
        }
        check("empty icon", Turn.UNKNOWN, classify(new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB)));

        check("text left", "left", Turn.fromText("200 m Rẽ trái vào Nguyễn Huệ"));
        check("text right", "right", Turn.fromText("In 400 ft - Turn right"));
        check("text uturn", "uturn", Turn.fromText("Quay đầu"));
        check("text arrived", Turn.ARRIVED, Turn.fromText("Bạn đã đến 12 Lê Lợi"));
        check("text arrival time", null, Turn.fromText("Đến nơi lúc 10:42"));
        check("text roundabout", Turn.UNKNOWN, Turn.fromText("Tại vòng xuyến, rẽ phải"));
        check("text street only", null, Turn.fromText("0 m về hướng Cách Mạng Tháng Tám"));

        check("150 m", 150.0, Turn.metres("150 m"));
        check("0 m", 0.0, Turn.metres("0 m"));
        check("1,2 km", 1200.0, Turn.metres("1,2 km"));
        check("1.2 km", 1200.0, Turn.metres("1.2 km"));
        check("1.653 km", 1653000.0, Turn.metres("1.653 km"));
        check("no distance", -1.0, Turn.metres("Đang tính lại"));

        String trip = "1 phút · 550 m · Dự kiến 23:40";
        check("title right", "\u27A1\u27A1\u27A1 150 m", Turn.title("right", "150 m", "Lê Lợi"));
        check("title no distance", "Lê Lợi", Turn.title("straight", "", "Lê Lợi"));
        check("title zero", "Lê Lợi", Turn.title("straight", "0 m", "Lê Lợi"));
        check("title arrived", "ĐÍCH ĐẾN", Turn.title(Turn.ARRIVED, "", "12 Lê Lợi"));
        check("title roundabout", "XEM BẢN ĐỒ 300 m", Turn.title(Turn.UNKNOWN, "300 m", "Lê Lợi"));
        check("title straight", "ĐI THẲNG 1,2 km", Turn.title("straight", "1,2 km", "Lê Lợi"));
        check("title uturn", "QUAY ĐẦU 80 m", Turn.title("uturn", "80 m", "Lê Lợi"));
        check("says right", "Rẽ phải vào Lê Lợi", Turn.sentence("right", "150 m", "Lê Lợi"));
        check("says left towards", "Rẽ trái về hướng Lê Lợi", Turn.sentence("left", "150 m", "về hướng Lê Lợi"));
        check("says straight", "Theo đường Lê Lợi", Turn.sentence("straight", "1,2 km", "Lê Lợi"));
        check("says straight road", "Theo Đường 3 Tháng 2", Turn.sentence("straight", "1,2 km", "Đường 3 Tháng 2"));
        check("says straight highway", "Theo QL1A", Turn.sentence("straight", "1,2 km", "QL1A"));
        check("says uturn", "Trên đường Lê Lợi", Turn.sentence("uturn", "80 m", "Lê Lợi"));
        check("says no distance", "Lê Lợi", Turn.sentence("straight", "0 m", "Lê Lợi"));
        check("says once", "Rẽ phải vào Lê Lợi", Turn.sentence("right", "150 m", "Rẽ phải vào Lê Lợi"));
        check("says arrived", "Đã đến 12 Lê Lợi", Turn.sentence(Turn.ARRIVED, "", "12 Lê Lợi"));
        check("says arrived once", "Đã đến nơi", Turn.sentence(Turn.ARRIVED, "", "Đã đến nơi"));
        check("tall two words", "1,2 km Trường Chinh", Turn.gearTallTitle("straight", "1,2 km", "Trường Chinh"));
        check("tall Nguyen", "200 m Ng. Trường Tộ", Turn.gearTallTitle("left", "200 m", "Nguyễn Trường Tộ"));
        check("tall Nguyen Hue", "200 m Ng. Huệ", Turn.gearTallTitle("left", "200 m", "Đường Nguyễn Huệ"));
        check("tall Thuong", "200 m Lý Th. Kiệt", Turn.gearTallTitle("left", "200 m", "Lý Thường Kiệt"));
        check("tall Nguyen four", "200 m Ng. Thị Minh Khai", Turn.gearTallTitle("left", "200 m", "Nguyễn Thị Minh Khai"));
        check("wide keeps Nguyen", "200 m - Nguyễn Huệ", Turn.gearTitle("left", "200 m", "Nguyễn Huệ"));
        check("tall six words", "80 m T.N.H.Thị Minh Khai", Turn.gearTallTitle("left", "80 m", "Trần Nguyễn Hoàng Thị Minh Khai"));
        check("tall four words", "80 m Cách Mạng Tháng Tám", Turn.gearTallTitle("uturn", "80 m", "Cách Mạng Tháng Tám"));
        check("tall fits", "80 m Nam Kỳ Khởi Nghĩa", Turn.gearTallTitle("left", "80 m", "Đường Nam Kỳ Khởi Nghĩa"));
        check("tall towards", "Lê Lợi", Turn.gearTallTitle("straight", "0 m", "về hướng Lê Lợi"));
        check("tall arrived", "Đích đến", Turn.gearTallTitle(Turn.ARRIVED, "", "12 Lê Lợi"));
        check("gear title", "150 m - Lê Lợi", Turn.gearTitle("left", "150 m", "Lê Lợi"));
        check("gear towards", "Lê Lợi", Turn.gearTitle("straight", "0 m", "về hướng Lê Lợi"));
        check("gear towards distance", "300 m - Lê Lợi", Turn.gearTitle("left", "300 m", "về hướng Lê Lợi"));
        check("gear long", "80 m - C.M.T.Tám", Turn.gearTitle("uturn", "80 m", "Cách Mạng Tháng Tám"));
        check("gear initials", "150 m - N.T.M.Khai", Turn.gearTitle("left", "150 m", "Nguyễn Thị Minh Khai"));
        check("gear prefix", "300 m - 3 Tháng 2", Turn.gearTitle("left", "300 m", "Đường 3 Tháng 2"));
        check("gear alone fits", "Cách Mạng Tháng Tám", Turn.gearTitle("left", "", "Cách Mạng Tháng Tám"));
        check("gear arrived", "Đích đến", Turn.gearTitle(Turn.ARRIVED, "", "12 Lê Lợi"));
        check("gear roundabout", "300 m - Xem bản đồ", Turn.gearTitle(Turn.UNKNOWN, "300 m", "Lê Lợi"));
        check("text full", "Lê Lợi\nCòn 550 m · 1 phút", Turn.text("150 m", "Lê Lợi", trip));
        check("text no distance", "Còn 550 m · 1 phút", Turn.text("", "Lê Lợi", trip));
        check("text no trip", "Lê Lợi", Turn.text("", "Lê Lợi", ""));

        check("stage far", 0, Turn.stage(1200));
        check("stage 450", 1, Turn.stage(450));
        check("stage 210", 1, Turn.stage(210));
        check("stage 200", 2, Turn.stage(200));
        check("stage 100", 2, Turn.stage(100));
        check("stage 60", 2, Turn.stage(60));
        check("stage 50", 3, Turn.stage(50));
        check("stage 0", 3, Turn.stage(0));
        check("text destination", Turn.APPROACH, Turn.fromText("200 m Điểm đến ở bên phải"));
        check("text turn before destination", "left", Turn.fromText("Rẽ trái, sau đó là điểm đến"));
        check("last leg", true, Turn.lastLeg("straight", "200 m", "1 phút · 200 m · Dự kiến 23:40"));
        check("last leg rounded", true, Turn.lastLeg(Turn.UNKNOWN, "190 m", "1 phút · 200 m · Dự kiến 23:40"));
        check("not last leg", false, Turn.lastLeg("straight", "150 m", trip));
        check("turn at the end", false, Turn.lastLeg("right", "200 m", "1 phút · 200 m · Dự kiến 23:40"));
        check("last leg without trip", false, Turn.lastLeg("straight", "200 m", ""));
        check("near maimo", "ĐÍCH ĐẾN 200 m", Turn.title(Turn.APPROACH, "200 m", "12 Lê Lợi"));
        check("near says", "Sắp đến 12 Lê Lợi", Turn.sentence(Turn.APPROACH, "200 m", "12 Lê Lợi"));
        check("near says once", "Điểm đến ở bên phải", Turn.sentence(Turn.APPROACH, "50 m", "Điểm đến ở bên phải"));
        check("near huawei", "Đích đến · 50 m", Turn.huaweiTitle(Turn.APPROACH, "50 m"));
        check("near huawei body", "Sắp đến 12 Lê Lợi", Turn.huaweiBody(Turn.APPROACH, "50 m", "12 Lê Lợi"));
        check("near gear", "50 m - Đích đến", Turn.gearTitle(Turn.APPROACH, "50 m", "12 Lê Lợi"));
        check("near tall", "50 m Đích đến", Turn.gearTallTitle(Turn.APPROACH, "50 m", "12 Lê Lợi"));
        check("stage unknown", 0, Turn.stage(-1));

        System.out.println(failed == 0 ? "ALL PASSED" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static String classify(BufferedImage src) {
        BufferedImage b = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, 48, 48, null);
        g.dispose();
        return Turn.fromIcon(b.getRGB(0, 0, 48, 48, null, 0, 48), 48, 48);
    }

    private static BufferedImage whiteOnClear(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                if (new Color(src.getRGB(x, y)).getRed() > 128) {
                    out.setRGB(x, y, 0xFFFFFFFF);
                }
            }
        }
        return out;
    }

    private static void check(String name, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) {
            failed++;
        }
        System.out.println((ok ? "ok   " : "FAIL ") + name + (ok ? "" : ": want " + want + ", got " + got));
    }
}
