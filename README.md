# Chiến lược chunking cho tài liệu CRM

Hệ thống CRM của tôi lưu hai loại tài liệu có cấu trúc rất khác nhau, nên không thể dùng chung một cách cắt chunk khi đưa vào pipeline RAG. Project này dựng một Spring Boot ứng dụng nhỏ, định nghĩa hai bean `TextSplitter` với hai chiến lược riêng: Token-based cho quy trình dạng bước và Header-based cho quy chế dạng đề mục. Ứng dụng chạy độc lập, không cần database hay model AI nào, chỉ để chứng minh cấu hình hoạt động thật trong Spring Context.

## 1. Hai loại tài liệu, hai bài toán cắt khác nhau

**Loại A - quy trình hoàn tiền.** Văn bản là một chuỗi các bước đánh số chặt chẽ: Bước 1 tiếp nhận, Bước 2 kiểm tra điều kiện, Bước 3 phê duyệt, Bước 4 chuyển khoản. Mỗi bước chỉ dài một hai câu, và các bước phụ thuộc lẫn nhau: điều kiện ở Bước 2 quyết định nhánh xử lý ở Bước 3, hạn mức ở Bước 3 quyết định ai ký ở bước sau. Nếu cắt rời từng bước ra từng chunk, lúc truy hồi mô hình chỉ nhìn thấy một mảnh quy trình và rất dễ trả lời thiếu: người dùng hỏi "hoàn tiền mất bao lâu" mà chunk chỉ chứa Bước 2 thì câu trả lời sẽ bỏ mất điều kiện tiên quyết ở Bước 1. Bài toán của Loại A là **giữ cụm bước liên tiếp đi cùng nhau**.

**Loại B - quy chế khách hàng thân thiết.** Văn bản dài, viết theo đề mục markdown: `# Chương I`, `## Điều 1`, `## Điều 2`... Mỗi Điều tự nó là một đơn vị ý nghĩa trọn vẹn (đối tượng áp dụng, quyền lợi, điều kiện thăng hạng), giữa các Điều gần như không có phụ thuộc chéo. Ở đây cắt theo kích thước token là dở, vì ranh giới token rơi ngẫu nhiên vào giữa một Điều, sinh ra chunk chứa nửa cuối Điều 1 dính nửa đầu Điều 2 - hai chủ đề khác nhau trộn làm một khiến embedding bị nhiễu. Bài toán của Loại B là **cắt đúng tại ranh giới đề mục**.

## 2. So sánh Token-based và Header-based

| Tiêu chí | Token-based (TokenTextSplitter) | Header-based (MarkdownHeaderTextSplitter) |
|---|---|---|
| Độ ổn định kích thước chunk | Cao - mọi chunk xoay quanh `chunkSize` token, dễ tính chi phí embedding | Thấp - chunk to nhỏ tùy độ dài từng đề mục, Điều dài cho chunk dài |
| Tôn trọng ranh giới ngữ nghĩa | Tương đối - chỉ né được ranh giới câu nhờ `minChunkSizeChars`, không hiểu cấu trúc văn bản | Cao - ranh giới cắt trùng đúng ranh giới chủ đề mà người soạn đã đánh dấu bằng heading |
| Nguy cơ cắt giữa một bước quy trình | Thấp nếu tham số đủ lớn (bước ngắn nằm gọn trong chunk), cao nếu để tham số mặc định nhỏ | Không áp dụng được - văn bản dạng bước hầu như không có heading để bám vào |
| Phù hợp Loại A (quy trình dạng bước) | Tốt khi `chunkSize` lớn và `minChunkSizeChars` cao | Kém - cả quy trình không có heading sẽ dồn thành một chunk duy nhất, mất khả năng điều khiển kích thước |
| Phù hợp Loại B (quy chế đề mục) | Kém - cắt mù theo token làm dính nội dung hai Điều liền kề | Tốt - mỗi Chương, mỗi Điều thành một chunk trọn vẹn |
| Chi phí cài đặt | Gần bằng không - Spring AI có sẵn, chỉ cần chỉnh tham số builder | Phải tự viết (khoảng 40 dòng kế thừa `TextSplitter`), đổi lại kiểm soát được luật cắt |

Với Loại A tôi chọn Token-based nhưng đẩy tham số lên lớn. Các bước hoàn tiền ngắn và liền mạch, bốn năm bước cộng lại mới vài trăm token, nên `chunkSize` 800 đủ ôm trọn cả cụm bước trong một chunk - thứ cần đi cùng nhau thì được ở cùng nhau. Văn bản dạng bước cũng gần như không có heading nên Header-based không có điểm bám, chọn nó là tự khóa tay mình.

Với Loại B tôi chọn Header-based vì mỗi Điều là một đơn vị ngữ nghĩa tự nhiên do chính người soạn quy chế vạch sẵn. Cắt theo heading cho chunk trùng khít ranh giới chủ đề: một chunk nói đúng một chuyện, embedding sạch, truy hồi trả về nguyên vẹn Điều liên quan thay vì hai nửa Điều dính nhau.

## 3. Mã nguồn cấu hình

`TextSplitterConfig` đăng ký hai bean, mỗi bean gắn với một loại tài liệu:

```java
package vn.rikkei.crm.chunking.config;

import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import vn.rikkei.crm.chunking.splitter.MarkdownHeaderTextSplitter;

@Configuration
public class TextSplitterConfig {

    // danh cho tai lieu Loai A dang cac buoc quy trinh
    @Bean(name = "stepProcessSplitter")
    public TextSplitter stepProcessSplitter() {
        return TokenTextSplitter.builder()
                .withChunkSize(800)              // du lon de mot cum nhieu buoc lien tiep nam tron mot chunk
                .withMinChunkSizeChars(350)      // khong cat non giua cau, giu tron y cua tung buoc
                .withMinChunkLengthToEmbed(5)
                .withMaxNumChunks(10000)
                .withKeepSeparator(true)
                .build();
    }

    // danh cho tai lieu Loai B chia theo de muc # va ##
    @Bean(name = "headerSectionSplitter")
    public TextSplitter headerSectionSplitter() {
        return new MarkdownHeaderTextSplitter(2);
    }
}
```

Hai con số quan trọng nhất nằm ở bean thứ nhất. `chunkSize = 800` token, gấp gần bốn lần mặc định, vì một bước quy trình chỉ chừng 40-60 token: với 800 token, cả quy trình chục bước vẫn nằm gọn một chunk, không bước nào bị bỏ rơi khỏi ngữ cảnh của các bước quanh nó. `minChunkSizeChars = 350` nâng sàn kích thước lên cao: splitter chỉ được phép co chunk về ranh giới câu khi phần giữ lại vẫn dài quá 350 ký tự, nhờ đó không bao giờ xuất hiện chunk cụt vài chục ký tự chứa nửa ý của một bước.

`MarkdownHeaderTextSplitter` là lớp tự cài đặt, kế thừa `TextSplitter` của Spring AI nên dùng được ở mọi chỗ nhận `TextSplitter`:

```java
package vn.rikkei.crm.chunking.splitter;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.transformer.splitter.TextSplitter;

// chia van ban theo tieu de markdown: moi lan gap dong bat dau bang # (toi da headerLevel dau #) thi mo chunk moi
public class MarkdownHeaderTextSplitter extends TextSplitter {

    private final int headerLevel;

    public MarkdownHeaderTextSplitter(int headerLevel) {
        this.headerLevel = headerLevel;
    }

    @Override
    protected List<String> splitText(String text) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : text.split("\n")) {
            if (isHeader(line) && current.length() > 0) {
                chunks.add(current.toString().trim());
                current = new StringBuilder();
            }
            current.append(line).append('\n');
        }
        if (current.length() > 0) {
            chunks.add(current.toString().trim());
        }
        chunks.removeIf(String::isBlank);
        return chunks;
    }

    private boolean isHeader(String line) {
        String trimmed = line.strip();
        if (!trimmed.startsWith("#")) {
            return false;
        }
        int count = 0;
        while (count < trimmed.length() && trimmed.charAt(count) == '#') {
            count++;
        }
        return count <= this.headerLevel && count < trimmed.length() && trimmed.charAt(count) == ' ';
    }
}
```

Tham số `headerLevel = 2` nghĩa là chỉ `#` và `##` mở chunk mới; nếu quy chế có `###` ghi chú nhỏ bên trong một Điều thì phần đó vẫn dính liền với Điều chứa nó, không bị tách rời.

## 4. Cơ chế bảo vệ ngữ cảnh

Điểm dễ hỏng nhất của chunking cho Loại A là cắt đứt mạch giữa hai bước liên quan. Ba tham số phối hợp chặn chuyện đó:

- **`chunkSize = 800` giữ cụm bước liên tiếp.** Cửa sổ token đủ rộng để chuỗi bước phụ thuộc nhau (điều kiện ở bước trước, hành động ở bước sau) luôn xuất hiện cùng nhau trong một chunk. Mô hình đọc chunk sẽ thấy toàn cảnh quy trình chứ không phải một lát cắt giữa chừng.
- **`minChunkSizeChars = 350` là chốt chặn chunk cụt.** Cách `TokenTextSplitter` hoạt động: lấy đủ 800 token, rồi lùi về dấu kết câu gần nhất để không đứt giữa câu - nhưng chỉ lùi khi vị trí dấu câu đó vượt quá 350 ký tự. Nghĩa là việc cắt tại ranh giới câu chỉ được chấp nhận khi chunk đã đủ dài; không bao giờ có chuyện vì chiều một dấu chấm sớm mà sinh ra chunk vài chục ký tự chứa mỗi tiêu đề "Bước 3:" trơ trọi. Mọi chunk sinh ra hoặc dài trên 350 ký tự và kết thúc gọn ở cuối câu, hoặc là phần đuôi cuối cùng của văn bản.
- **`keepSeparator = true` giữ nguyên xuống dòng.** Mặc định splitter có thể ép các dòng về một dòng dài; bật cờ này thì ký tự xuống dòng giữa các bước được giữ lại, cấu trúc "mỗi bước một dòng" còn nguyên trong chunk, mô hình vẫn nhận ra danh sách bước thay vì một khối chữ dính liền.

Còn `minChunkLengthToEmbed = 5` lọc bỏ mảnh rác dưới 5 ký tự khỏi kết quả, và `maxNumChunks = 10000` chỉ là trần an toàn chống văn bản lỗi sinh vô hạn chunk.

Với Loại B, cơ chế bảo vệ nằm ngay trong luật cắt: ranh giới chunk trùng ranh giới đề mục, nên từng Điều đi nguyên vẹn vào một chunk kèm chính tiêu đề của nó - tiêu đề `## Dieu 1: Doi tuong ap dung` nằm trong chunk đóng vai trò nhãn ngữ cảnh, giúp embedding lẫn mô hình sinh đều biết đoạn văn thuộc Điều nào, Chương nào.

## 5. Cách chạy và minh chứng

Chỉ cần JDK 17, không cần cài đặt database, không cần Ollama hay API key nào:

```bash
cd AIIntegration-Session8-bai2
./gradlew bootRun
```

Trên Windows dùng `gradlew.bat bootRun`. Khi khởi động, `SplitterDemoRunner` in ra danh sách bean `TextSplitter` đã đăng ký (tên bean + class) rồi chạy thử hai splitter trên hai văn bản mẫu: quy trình hoàn tiền 4 bước qua `stepProcessSplitter` và quy chế 1 Chương 2 Điều qua `headerSectionSplitter`, in số chunk cùng 60 ký tự đầu của từng chunk.

### Log chạy thật

Log console thu được khi chạy `./gradlew bootRun` trên máy phát triển: hai bean khởi tạo thành công trong Spring Context không lỗi, ứng dụng không cần database hay dịch vụ AI nào để chứng minh việc đăng ký splitter.

```
2026-08-24T06:35:31.426+07:00  INFO 19180 --- [           main] v.r.crm.chunking.CrmChunkingApplication  : Starting CrmChunkingApplication using Java 17.0.17 with PID 19180
2026-08-24T06:35:31.427+07:00  INFO 19180 --- [           main] v.r.crm.chunking.CrmChunkingApplication  : No active profile set, falling back to 1 default profile: "default"
2026-08-24T06:35:31.946+07:00  INFO 19180 --- [           main] v.r.crm.chunking.CrmChunkingApplication  : Started CrmChunkingApplication in 0.879 seconds (process running for 1.15)
2026-08-24T06:35:31.949+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      : So bean TextSplitter trong Spring Context: 2
2026-08-24T06:35:31.951+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      : Bean da dang ky: stepProcessSplitter -> TokenTextSplitter
2026-08-24T06:35:31.951+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      : Bean da dang ky: headerSectionSplitter -> MarkdownHeaderTextSplitter
2026-08-24T06:35:32.020+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      : [stepProcessSplitter] tao ra 1 chunk
2026-08-24T06:35:32.020+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      :   chunk 1: Buoc 1: Tiep nhan yeu cau hoan tien tu khach hang qua hotlin...
2026-08-24T06:35:32.021+07:00  INFO 19180 --- [           main] o.s.a.transformer.splitter.TextSplitter  : Splitting up document into 3 chunks.
2026-08-24T06:35:32.021+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      : [headerSectionSplitter] tao ra 3 chunk
2026-08-24T06:35:32.021+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      :   chunk 1: # Chuong I: Quy dinh chung Quy che ap dung cho toan bo khach...
2026-08-24T06:35:32.021+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      :   chunk 2: ## Dieu 1: Doi tuong ap dung Khach hang co tong chi tieu tu ...
2026-08-24T06:35:32.021+07:00  INFO 19180 --- [           main] v.r.crm.chunking.SplitterDemoRunner      :   chunk 3: ## Dieu 2: Quyen loi thanh vien Thanh vien hang Vang duoc gi...
```

Kết quả khớp phân tích ở trên: bốn bước hoàn tiền đi cùng nhau trong một chunk duy nhất nhờ tham số 800/350, còn quy chế được tách đúng ba phần theo ranh giới đề mục.
