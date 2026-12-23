package app.maimonav;

/** Example instructions for the test buttons and the preview. */
enum Sample {
    LEFT("left", "Rẽ trái", "200 m", "Nguyễn Trường Tộ"),
    RIGHT("right", "Rẽ phải", "150 m", "Lê Lợi"),
    STRAIGHT("straight", "Đi thẳng", "1,2 km", "Trường Chinh"),
    UTURN("uturn", "Quay đầu", "80 m", "Cách Mạng Tháng Tám"),
    ARRIVED(Turn.ARRIVED, "Đích đến", "", "12 Lê Lợi");

    final String id;
    final String label;
    final String distance;
    final String street;

    Sample(String id, String label, String distance, String street) {
        this.id = id;
        this.label = label;
        this.distance = distance;
        this.street = street;
    }

    static Sample of(String id) {
        for (Sample s : values()) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }

    String gearTitle() {
        return Turn.gearTitle(id, distance, street);
    }

    String gearTallTitle() {
        return Turn.gearTallTitle(id, distance, street);
    }

    String huaweiTitle() {
        return Turn.huaweiTitle(id, distance);
    }

    String huaweiText() {
        return Turn.huaweiBody(id, distance, street);
    }

    String maimoTitle() {
        return Turn.title(id, distance, street);
    }

    String maimoText() {
        return Turn.text(distance, Turn.sentence(id, distance, street), "");
    }
}
