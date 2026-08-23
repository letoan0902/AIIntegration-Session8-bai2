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
