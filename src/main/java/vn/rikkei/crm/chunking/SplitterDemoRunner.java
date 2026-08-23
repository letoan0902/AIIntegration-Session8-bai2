package vn.rikkei.crm.chunking;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

// in danh sach bean TextSplitter da dang ky trong context roi chay thu tren hai van ban mau
@Component
public class SplitterDemoRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SplitterDemoRunner.class);

    private final Map<String, TextSplitter> splitters;

    // Spring tiem moi bean TextSplitter vao Map theo ten bean
    public SplitterDemoRunner(Map<String, TextSplitter> splitters) {
        this.splitters = splitters;
    }

    @Override
    public void run(String... args) {
        log.info("So bean TextSplitter trong Spring Context: {}", splitters.size());
        splitters.forEach((name, splitter) ->
                log.info("Bean da dang ky: {} -> {}", name, splitter.getClass().getSimpleName()));

        // van ban mau Loai A: quy trinh hoan tien 4 buoc, moi buoc 2 cau
        String docA = """
                Buoc 1: Tiep nhan yeu cau hoan tien tu khach hang qua hotline hoac email. Nhan vien ghi nhan ma don hang va ly do hoan tien vao he thong CRM.
                Buoc 2: Kiem tra dieu kien hoan tien theo chinh sach hien hanh. Don hang phai con trong han 7 ngay va san pham chua qua su dung.
                Buoc 3: Trinh truong bo phan phe duyet khoan hoan tien. Neu so tien vuot 5 trieu dong thi can them phe duyet cua giam doc.
                Buoc 4: Chuyen khoan cho khach hang trong vong 3 ngay lam viec. He thong gui email xac nhan va dong yeu cau tren CRM.
                """;

        // van ban mau Loai B: quy che khach hang than thiet chia de muc markdown
        String docB = """
                # Chuong I: Quy dinh chung
                Quy che ap dung cho toan bo khach hang than thiet cua cong ty.
                ## Dieu 1: Doi tuong ap dung
                Khach hang co tong chi tieu tu 10 trieu dong mot nam duoc xet hang thanh vien. Hang thanh vien gom Bac, Vang va Kim cuong.
                ## Dieu 2: Quyen loi thanh vien
                Thanh vien hang Vang duoc giam 5 phan tram moi don hang. Thanh vien hang Kim cuong duoc giam 10 phan tram va duoc uu tien ho tro.
                """;

        demo("stepProcessSplitter", docA);
        demo("headerSectionSplitter", docB);
    }

    private void demo(String beanName, String text) {
        TextSplitter splitter = splitters.get(beanName);
        List<Document> chunks = splitter.apply(List.of(new Document(text)));
        log.info("[{}] tao ra {} chunk", beanName, chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            String preview = chunks.get(i).getText().replace("\n", " ");
            log.info("  chunk {}: {}...", i + 1, preview.substring(0, Math.min(60, preview.length())));
        }
    }
}
