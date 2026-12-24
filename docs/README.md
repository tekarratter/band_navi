# Nghiên cứu và thử nghiệm

Ghi lại các hướng đã tìm hiểu để đưa chỉ đường của Google Maps lên từng thiết bị: hướng nào dùng được,
hướng nào đã bỏ và vì sao. Cập nhật 25/12/2026, ứng với Band_Navi 0.73. Mã trong kho này đang là bản 0.58,
nên vài phần dưới đây chưa có trong mã.

Cách đọc cột kết quả:

- **Đã thử**: đã chạy trên thiết bị thật.
- **Đọc mã**: kết luận từ mã hoặc tài liệu, chưa chạy thử.
- **Chưa rõ**: chưa có bằng chứng.

Điện thoại dùng để thử: Galaxy Note 8, Android 9, Google Maps 26.40.

## Tóm tắt

| Thiết bị | Đang dùng | Hình, bản đồ thật |
|---|---|---|
| Maimo Watch R | Thẻ chữ qua Maimo Fit | Chưa có cách phù hợp |
| Samsung Galaxy Gear Fit (SM-R350) | Bản đồ vẽ qua CUP | Được, khoảng 0,1–1,3 giây mỗi hình |
| Huawei Band 9 | Thẻ chữ với ◀ ▶ ▲ qua Huawei Health | Mới được bằng tay qua mặt Gallery, khoảng 8 giây mỗi ảnh |
| Xiaomi Smart Band | Chưa hỗ trợ | Có dự án khác làm được trên Band 9 Pro |

## Google Maps

| Việc | Kết quả |
|---|---|
| Đọc thông báo dẫn đường | **Đã thử.** Có khoảng cách, tên đường, thời gian còn lại và hình mũi tên. Hướng rẽ phần lớn chỉ nằm trong hình, nên app phải nhận dạng hình. |
| Báo đã tới nơi | **Đã thử.** Thông báo không nói "đã đến". App suy ra khi chặng cuối mất số mét, hoặc khi quá giờ dự kiến mà thông báo đứng yên. |
| Tìm lại đường | **Đã thử.** Maps đổi qua lại vài dòng trạng thái nhiều lần mỗi giây, nên phải lọc trước khi gửi. |
| Không có mạng | **Đã thử.** Chỉ tìm được đường ô tô; xe máy, đi bộ và giao thông công cộng đều đòi mạng. |

Đường đi đầy đủ của Maps không có trong thông báo. Bản đồ trên thiết bị do app tự vẽ từ dữ liệu OpenStreetMap
trên máy: tìm con đường mà Maps nhắc tới, hoặc đi theo đường hiện tại đúng số mét Maps báo.

## Maimo Watch R

| Hướng | Kết quả |
|---|---|
| Thẻ thông báo qua Maimo Fit | **Đã thử, đang dùng.** Maimo Fit bỏ qua thông báo cố định và thông báo có thanh tiến trình, nên thông báo của Maps không tự sang được. |
| Biểu tượng riêng cho từng hướng | **Đã thử, không được.** Đồng hồ luôn hiện hình tin nhắn chung. |
| Mũi tên bằng ký tự | **Đã thử.** Chỉ hiện ⬅ ➡ • 👉, cỡ nhỏ. |
| Hiện qua màn hình nghe nhạc | **Đã thử, đã bỏ.** Chữ không to hơn. |
| Phân biệt trái, phải bằng số lần rung | **Đã thử, đã bỏ.** Hai thẻ cách nhau dưới khoảng 5 giây chỉ rung một lần, dễ hiểu nhầm hướng. |
| Ảnh nền mặt đồng hồ | **Đã thử.** Lần đầu 108 giây, sau đó khoảng 17 giây mỗi ảnh, chỉ làm bằng tay trong Maimo Fit. |
| Cài app lên đồng hồ | **Đọc mã.** Không thấy lối cài app trong Maimo Fit. |

## Samsung Galaxy Gear Fit

| Hướng | Kết quả |
|---|---|
| Thẻ thông báo qua Gear Fit Manager | **Đã thử, được.** Hiện đúng biểu tượng app nhưng luôn ở cỡ 63×63. Vòng nhớ biểu tượng theo mã gói, muốn đổi hình phải đổi mã gói. |
| Vẽ bằng thư viện CUP của Samsung | **Đã thử, đang dùng.** Hình 432×128, màn dọc 128×432. |
| Chia màn hình thành nhiều ô để gửi nhanh hơn | **Đã thử, chậm hơn.** Một hình 0,15 giây, 4 ô 0,20, 8 ô 0,29, 16 ô 0,49. |
| Gửi hình liên tục | **Đã thử, không nên.** Vòng từng bị treo rồi hết pin. App gửi từng hình, chờ vòng trả lời, và chỉ vẽ lại khi xe đã đi đủ xa. |
| Giữ màn hình sáng | **Đã thử.** `resume()` không làm sáng màn; hình mới hoặc `showToast()` thì có. Chưa đo pin khi bật cả chuyến. |

Ghi chú khi dùng CUP trên Android 9:

- Khi nối dịch vụ phải chỉ rõ gói `com.samsung.android.wms`.
- Phải bật chế độ màn dọc trước khi kết nối. Nếu không, vòng sẽ mở màn ngang.
- Nút quay lại của vòng che phần dưới của màn dọc, từ khoảng dòng 350.

## Huawei Band 9

| Hướng | Kết quả |
|---|---|
| Thẻ thông báo qua Huawei Health | **Đã thử, đang dùng.** Có rung và tự sáng màn khi bật mục sáng màn trong cài đặt thông báo của vòng. |
| Ký tự mũi tên | **Đã thử.** Hiện được ← → ↑ ◀ ▶ ▲ █ ▄ ▌ ◢ ◣ ◤ ◥; không hiện ⬅ ➡ ⬆ ↩ ↰ ↱ ▀ ▐ ░ và emoji. |
| Mũi tên to, bản đồ ghép từ ký tự | **Đã thử, chỉ để thử nghiệm.** Hiện được nhưng xấu và hơi lệch cột. |
| Ảnh trong thông báo | **Không được.** Nhật ký Huawei Health ghi vòng này không hỗ trợ. |
| Biểu tượng app trong thẻ | **Nhiều khả năng không được.** Vòng hiện hình tin nhắn chung. |
| Wear Engine | **Đọc tài liệu.** Cần tài khoản nhà phát triển Huawei được duyệt; tài khoản cá nhân chỉ có thông tin thiết bị và thông báo. |
| Ảnh qua mặt đồng hồ Gallery | **Đã thử, được.** Khoảng 8 giây mỗi ảnh, phần truyền khoảng 2 giây. Phải làm bằng tay trong Huawei Health, giờ luôn đè lên ảnh. |
| Gửi thẳng mặt đồng hồ qua Bluetooth | **Đang tìm hiểu**, xem mục dưới. |

### Gửi thẳng mặt đồng hồ, theo Gadgetbridge

Ý tưởng: đóng gói mỗi chỉ dẫn thành một mặt đồng hồ có sẵn hình rồi chuyển vòng sang mặt đó, như BandGo làm với
Xiaomi Band 9 Pro. [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) đã có mã gửi, chọn và xóa
mặt đồng hồ cho thiết bị Huawei, nối qua Bluetooth LE.

Đã biết từ mã và tài liệu:

- Band 9 có trong danh sách của Gadgetbridge nhưng mới ở mức thử nghiệm.
- File mặt đồng hồ là một file zip, có `description.xml` và mục `com.huawei.watchface`.
- Muốn giữ dữ liệu đã ghép thì cần ID tài khoản Huawei; nếu không, phải đặt lại vòng.
- Phải chặn Huawei Health trong lúc nối, nên khi đó thẻ chữ không tới vòng.
- Firmware mới có thể từ chối mặt tự làm: theo [thảo luận của Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge/issues/6005),
  Huawei đã đổi cách gửi mặt đồng hồ trên HarmonyOS 6.x và thêm chữ ký do máy chủ của hãng cấp. Lỗi được báo trên
  Watch GT 6 và GT Runner 2. Không tìm cách vượt qua chữ ký này.
- Chưa thấy ai báo đã cài được mặt tự làm trên Band 8 hay Band 9.

Định dạng ảnh bên trong đã rõ (BGRA, nén các dãy cùng màu), nhưng phần bố cục thì chưa. Vì vậy chưa tạo được mặt mới
từ đầu, chỉ thay được ảnh trong một mặt có sẵn mà mình có quyền sửa. Công cụ thử [huawei_face.py](../tools/huawei_face.py) làm việc này, đã
chạy đúng trên máy tính với dữ liệu giả, chưa thử với mặt thật hay trên vòng. Hình bản đồ 194×368 nén còn khoảng 37 KB.

Thứ tự thử: xem phiên bản HarmonyOS của vòng, cài một mặt gốc chưa sửa bằng Gadgetbridge, rồi mới cài mặt đã thay ảnh
và đo thời gian. Nếu mặt gốc cũng không cài được thì dừng hướng này.

Tham khảo về định dạng: [Huawei-hwt-Watchface-Tools](https://github.com/emrahb-ai/Huawei-hwt-Watchface-Tools),
[HuaweiWatchfaceRepacker](https://github.com/NanoGolum/HuaweiWatchfaceRepacker).

Chưa rõ: Band 9 có nhận mặt đồng hồ tự làm không, mỗi lần gửi mất bao lâu, và vòng có rung khi đổi mặt không.

## Xiaomi Smart Band

Chưa thử trên thiết bị nào. Hai dự án tham khảo:

- [BandGo](https://github.com/BaoHien1504/BandGo) (AGPL-3.0): gửi mỗi chỉ dẫn thành một mặt đồng hồ viết bằng Lua.
  Tác giả đã thử trên Smart Band 9 Pro bản quốc tế; Band 8 Pro và 10 Pro chưa thử; Band 8, 9, 10 thường và
  Band 7 Pro không hỗ trợ. Cần khóa band lấy từ nhật ký Mi Fitness.
- [BandNav](https://minhngoc2512.github.io/bandnav): chỉ cho Smart Band 10, cài app riêng lên band. Mã của app không
  được công bố.

Thẻ chữ qua Mi Fitness có thể làm giống Huawei Band 9, nhưng chưa thử.

## Thông tin cần giữ kín

Khóa band, ID tài khoản Huawei và file nhật ký của Mi Fitness hay Huawei Health là dữ liệu riêng.
Đừng gửi cho ai và đừng đưa lên kho này, kể cả khi báo lỗi.

## Giấy phép

Mã trong kho này không chép từ BandGo hay Gadgetbridge. Cả hai dùng AGPL-3.0: nếu sau này dùng mã của họ,
bản phát hành phải theo giấy phép đó và ghi nguồn.
