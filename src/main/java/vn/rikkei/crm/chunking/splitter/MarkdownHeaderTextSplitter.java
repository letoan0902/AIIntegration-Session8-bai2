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
