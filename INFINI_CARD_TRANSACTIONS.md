# Giao dịch thẻ Infini

## API

| Request | Mô tả |
| --- | --- |
| `GET {api.prefix}/infini-cards/transactions` | Giao dịch của user. Lọc: `last4`, `merchant`, `type`, `status`, `fromTime`, `toTime`, `page` |
| `POST {api.prefix}/infini-cards/transactions/sync` | Lấy giao dịch mới nhất từ Infini cho thẻ của user (mỗi thẻ tối đa 1 lần / 30 giây). Trả `synced`, `failed` |
| `GET {api.prefix}/admin/infini-cards/transactions` | Cho admin, thêm lọc `userId`, `username` |

`type`: `consume`, `refund`, `reversal`, `clearing`, `top_up`, `redeem`, `apply_card`. `status`: `pending`, `authorized`, `completed`, `failed`. Các giá trị lấy từ tài liệu webhook; tài liệu API lịch sử chỉ nêu ví dụ `Consume` / `Completed` nên backend lưu chữ thường.

## Đồng bộ

- Nguồn: `GET /v2/cards/transactions?id=` (`page_size` 100, đọc hết các trang).
- API này **không trả mã giao dịch**, nên mỗi lần đồng bộ thay toàn bộ danh sách của thẻ. Phản hồi rỗng không xóa lịch sử đã có. Lỗi một trang thì không lưu gì.
- Khi nào chạy: scheduler (mỗi 60 giây, tối đa 10 thẻ chưa đồng bộ quá 5 phút), nút Refresh của user, và webhook `card.transaction`.

## Đồng bộ số dư (mặc định TẮT)

Bật bằng `INFINI_BALANCE_SYNC_ENABLED=true`. Khi bật, mỗi lần đồng bộ đọc `available_balance` của thẻ và:

| Thẻ | Thay đổi |
| --- | --- |
| `ACTIVE` | `remaining_amount` = số dư Infini; chênh lệch cộng vào `allocated` và `total` của ví |
| `BLOCKED` | `locked_amount` = số dư Infini; chênh lệch cộng vào `frozen` và `total` |

- `available` không bao giờ đổi. Giá trị tuyệt đối nên đồng bộ lại nhiều lần không trừ hai lần.
- Bỏ qua khi thẻ đang có lệnh nạp/rút chưa xong hoặc vừa đổi trong lúc đọc; không bao giờ làm ví âm.
- Mỗi thay đổi ghi vào `infini_balance_adjustments`.
- Số dư **tăng** cũng được ghi có cho khách (hoàn tiền). Nếu bạn nạp tay vào thẻ trên dashboard Infini, khách cũng được cộng.

Trước khi bật: sao lưu DB và kiểm tra trên một giao dịch thật rằng `available_balance` giảm khi mua (giả định này chưa được kiểm chứng).

## Cấu hình và database

- `INFINI_TRANSACTION_SYNC_DELAY_MS` (mặc định 60000), `INFINI_BALANCE_SYNC_ENABLED` (mặc định `false`).
- Flyway V18: `infini_card_transactions`, `infini_balance_adjustments`, cột `cards_infini.synced_at`.

## Cashback

- Chi tiêu tính từ giao dịch Infini: `consume` đã `completed`, trừ `refund` và `reversal` đã `completed`. Không tính phí. `clearing` không tính.
- Tính theo tháng của `transaction_time` (UTC), mỗi 30 phút. Trong 7 ngày đầu tháng tính lại cả tháng trước.
- Chỉ sửa dòng `PENDING`. Nếu hoàn tiền làm chi tiêu xuống dưới mọi bậc thì dòng `PENDING` bị xóa.
- User không có giao dịch Infini trong tháng: dòng cũ được giữ nguyên.
- Duyệt cashback cộng vào `available` và `total` của ví.
- Cách tính cần được đối chiếu lại với giao dịch thật.

## Thống kê tài chính của user (admin)

Khối giao dịch thẻ lấy từ giao dịch Infini: `posted` = mua đã `completed`, `pending` = mua `pending`/`authorized`, `failed` = mua `failed`, `reversed` = `refund`/`reversal` đã `completed`.

Tham khảo: [Card API](https://developer.infini.money/docs/en/card-api), [Webhook](https://developer.infini.money/docs/en/7-webhook).
