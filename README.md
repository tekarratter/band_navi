# Band_Navi

![Band_Navi trên Maimo Watch R, Samsung Galaxy Gear Fit và Huawei Band 9](docs/band-navi.png)

Đưa chỉ đường từng chặng của Google Maps từ điện thoại Android lên vòng tay và đồng hồ.
App đọc thông báo dẫn đường của Google Maps rồi gửi hướng rẽ, khoảng cách và tên đường.

| Thiết bị | Hiển thị | Qua app |
|---|---|---|
| Maimo Watch R | Chữ và mũi tên | Maimo Fit |
| Samsung Galaxy Gear Fit (SM-R350) | Chữ, hình vẽ, bản đồ; màn ngang và dọc | Gear Fit Manager |
| Huawei Band 9 | Chữ và mũi tên; hình vẽ và bản đồ bằng ký tự (thử nghiệm ★) | Huawei Health |

Đã thử trên Galaxy Note 8 (Android 9). Chưa kiểm chứng đầy đủ trên đường thật: luôn nhìn đường trước.

## Gear Fit: màn ngang và màn dọc

![Hình động: chỉ đường trên Gear Fit đổi lần lượt năm hướng](docs/gear-fit.svg)

Hình minh họa theo bản thiết kế; màn hình thật khác đôi chút về màu và cỡ chữ.

## Giao diện

![Màn hình app khi chọn từng thiết bị](docs/ung-dung.png)

Chọn thiết bị ở trên cùng, xem trước đúng nội dung sẽ gửi, rồi bấm gửi thử. Hình Gear Fit là hình app thật sự gửi
sang; Watch R và Band 9 là hình mô phỏng theo màn hình thật.

## Build

Cần Windows PowerShell, không dùng Gradle. Các thành phần sau không kèm trong kho:

- `tools\jdk\<jdk-17>`
- `tools\build-tools_r34-windows\android-14` (Android build-tools 34)
- `tools\platform-34-ext7_r03\android-34` (Android platform 34)
- `tools\platform-tools` (adb)
- `app\libs\cup-v1.0.0.jar`: thư viện CUP của Samsung, có trong
  [Samsung-Gear-Fit-Xamarin-Binding](https://github.com/wsvdmeer/Samsung-Gear-Fit-Xamarin-Binding)

Chạy `app\build.ps1`; các APK nằm trong `app\out`. Lần đầu script tự tạo khóa ký `app\debug.keystore`.
Giữ khóa này: bản cập nhật phải ký cùng khóa với bản đang cài.

## Cài đặt

1. Cài `main.apk`; thêm `left`, `right`, `straight`, `uturn`, `card` cho Watch R, và các `gear-*` cho Gear Fit.
2. Cho Band_Navi quyền đọc thông báo và vị trí.
3. Bật thông báo trong app của thiết bị: các app RẼ TRÁI, RẼ PHẢI... cho Watch R; các app "Gear ..." cho Gear Fit;
   Band_Navi cho Band 9. Tắt mục Band_Navi trong Gear Fit Manager để thẻ của Band 9 không bị chép sang;
   với Maimo Fit, thẻ Band 9 có sẵn thanh tiến trình trống để app đó bỏ qua.
4. Trên Band 9, vào Cài đặt › Thông báo: bật mục sáng màn hình khi có tin nhắn, bỏ chọn mục chỉ sáng khi đeo trên tay.

## Mốc nhắc

Mỗi chỉ dẫn được gửi ngay khi Google Maps đổi sang nó, rồi nhắc lại khi còn 1000 m, 200 m và 50 m.
Đoạn cuối hiện thẻ "Đích đến" kèm khoảng cách.

## Kiểm thử

Trong `app\test`: `TurnTest` (nhận hướng rẽ), `RoadsTest` (tìm đường ở các ngã rẽ thật),
`StripTest` và `LinesTest` (sơ đồ ngã rẽ và mũi tên của Band 9),
`KeepTest` (giữ nguyên câu chữ của Watch R và Gear Fit, so với `keep.txt`).

## Dữ liệu bản đồ

`app\assets-main\assets\roads.bin` gồm Sài Gòn và Bà Rịa, tạo bằng `map\make_roads.py`.
Dữ liệu © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), giấy phép ODbL.