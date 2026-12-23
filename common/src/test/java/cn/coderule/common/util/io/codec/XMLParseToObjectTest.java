package cn.coderule.common.util.io.codec;


import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * com.wolf.common.lang.xml
 *
 * @author YIK
 * @since 2022/01/18 上午11:30
 **/
public class XMLParseToObjectTest {

    @Test
    public void happy_path() {
        String happyXML = "<wallet>\n" +
                "<statuscoDe>22</statuscoDe>\n" +
                "<orderid/>\n" +
                "<refid>null</refid>\n" +
                "<amount/>\n" +
                "<statusmessage>No Mid Provided</statusmessage>\n" +
                "<ordertype/>\n" +
                "<checksum>null</checksum>\n" +
                "</wallet>";
        XmlSamplePOJO mobiKwikWallet = XMLUtil.toObject(happyXML, XmlSamplePOJO.class);
        assertNotNull(mobiKwikWallet, "xml parse to mobiKwikWallet should success");
    }

    @Test
    public void value_prefix_postfix_with_blank_string() {
        String happyXML = "<wallet>\n" +
                "<statuscode> 22 </statuscode>\n" +
                "<orderid/>\n" +
                "<refid>null</refid>\n" +
                "<amount> 100.01 </amount>\n" +
                "<statusmessage>No Mid Provided</statusmessage>\n" +
                "<ordertype/>\n" +
                "<checksum>null</checksum>\n" +
                "</wallet>";
        XmlSamplePOJO mobiKwikWallet = XMLUtil.toObject(happyXML, XmlSamplePOJO.class);
        assertNotNull(mobiKwikWallet, "xml parse to mobiKwikWallet should success");
        assertEquals(" 22 ", mobiKwikWallet.getStatusCode());
        assertEquals(BigDecimal.valueOf(100.01), mobiKwikWallet.getAmount());
    }

    @Test
    public void error_occur_with_bad_format() {
        String happyXML = "<wallet>\n" +
                "<statuscode> 22 <statuscode>\n" +//here bad format
                "<orderid/>\n" +
                "<refid>null</refid>\n" +
                "<amount> 100.01 </amount>\n" +
                "<statusmessage>No Mid Provided</statusmessage>\n" +
                "<ordertype/>\n" +
                "<checksum>null</checksum>\n" +
                "</wallet>";
        XmlSamplePOJO mobiKwikWallet = null;
        try {
            mobiKwikWallet = XMLUtil.toObject(happyXML, XmlSamplePOJO.class);
        } catch (Exception ignored) {

        } finally {
            assertNull(mobiKwikWallet, "xml parse to mobiKwikWallet should occur error");
        }


    }

    @Test
    public void error_occur_with_bad_value_datatype() {
        String happyXML = "<wallet>\n" +
                "<statuscode> 22 </statuscode>\n" +
                "<orderid/>\n" +
                "<refid>null</refid>\n" +
                "<amount> A100.01 </amount>\n" +//here bad format
                "<statusmessage>No Mid Provided</statusmessage>\n" +
                "<ordertype/>\n" +
                "<checksum>null</checksum>\n" +
                "</wallet>";
        XmlSamplePOJO mobiKwikWallet = null;
        try {
            mobiKwikWallet = XMLUtil.toObject(happyXML, XmlSamplePOJO.class);
        } catch (Exception e) {

        } finally {
            assertNull(mobiKwikWallet, "xml parse to mobiKwikWallet should occur error");
        }

    }

    private static final String STREAM_XML = "<wallet>\n" +
            "<statuscode> 22 </statuscode>\n" +
            "<amount> 100.01 </amount>\n" +
            "</wallet>";

    @Test
    public void toObject_reads_a_stream_or_reader_like_a_string() {
        XmlSamplePOJO fromString = XMLUtil.toObject(STREAM_XML, XmlSamplePOJO.class);

        XmlSamplePOJO fromStream = XMLUtil.toObject(
                new ByteArrayInputStream(STREAM_XML.getBytes(StandardCharsets.UTF_8)), XmlSamplePOJO.class);
        XmlSamplePOJO fromReader = XMLUtil.toObject(new StringReader(STREAM_XML), XmlSamplePOJO.class);

        assertNotNull(fromStream, "xml parse from a stream should success");
        assertEquals(" 22 ", fromStream.getStatusCode());
        assertEquals(fromString.getAmount(), fromStream.getAmount());
        assertEquals(" 22 ", fromReader.getStatusCode(), "xml parse from a reader should success");
        assertEquals(fromString.getAmount(), fromReader.getAmount());
    }

    @Test
    public void toObject_returns_null_when_a_stream_cannot_be_parsed() {
        InputStream failing = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("boom");
            }
        };

        assertNull(XMLUtil.toObject(failing, XmlSamplePOJO.class), "an unreadable stream is a parse error");
        assertNull(
                XMLUtil.toObject(new ByteArrayInputStream("<wallet><statuscode> 22 <statuscode></wallet>".getBytes(StandardCharsets.UTF_8)), XmlSamplePOJO.class),
                "malformed xml is a parse error"
        );
    }

    @Test
    public void toObject_closes_the_stream_once_parsing_is_done() {
        CloseTrackingInputStream in = new CloseTrackingInputStream(STREAM_XML);

        XMLUtil.toObject(in, XmlSamplePOJO.class);

        assertTrue(in.closed, "the stream is closed after parsing");
    }

    @Test
    public void toObject_closes_the_reader_once_parsing_is_done() {
        CloseTrackingReader reader = new CloseTrackingReader(STREAM_XML);

        XMLUtil.toObject(reader, XmlSamplePOJO.class);

        assertTrue(reader.closed, "the reader is closed after parsing");
    }

    private static class CloseTrackingReader extends java.io.FilterReader {
        private boolean closed;

        CloseTrackingReader(String content) {
            super(new java.io.StringReader(content));
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static class CloseTrackingInputStream extends ByteArrayInputStream {
        private boolean closed;

        CloseTrackingInputStream(String content) {
            super(content.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

}
