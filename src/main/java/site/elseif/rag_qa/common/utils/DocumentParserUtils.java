package site.elseif.rag_qa.common.utils;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.ooxml.extractor.POIXMLTextExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;

/**
 * 文档解析工具类
 */
@Component
public class DocumentParserUtils {

    /**
     * 解析文档内容
     */
    public String parse(InputStream inputStream, String fileType) throws IOException {
        return switch (fileType.toLowerCase()) {
            case "pdf" -> parsePdf(inputStream);
            case "doc" -> parseDoc(inputStream);
            case "docx" -> parseDocx(inputStream);
            case "md", "markdown", "txt", "text" -> parseText(inputStream);
            default -> throw new RuntimeException("不支持的文件类型：" + fileType);
        };
    }

    /**
     * 解析PDF
     */
    private String parsePdf(InputStream inputStream) throws IOException {
        try (PDDocument document = PDDocument.load(inputStream)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    /**
     * 解析DOC (Word 97-2003)
     */
    private String parseDoc(InputStream inputStream) throws IOException {
        try (HWPFDocument document = new HWPFDocument(inputStream);
             WordExtractor extractor = new WordExtractor(document)) {
            return extractor.getText();
        }
    }

    /**
     * 解析DOCX
     */
    private String parseDocx(InputStream inputStream) throws IOException {
        try (XWPFDocument document = new XWPFDocument(inputStream);
             POIXMLTextExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        }
    }

    /**
     * 解析纯文本
     */
    private String parseText(InputStream inputStream) throws IOException {
        return new String(inputStream.readAllBytes());
    }
}
