/**
 * Reads and writes the common wire values of a {@link cn.coderule.common.io.buffer.Buffer} at
 * an absolute index.
 *
 * <pre>
 * writer     BufferWriter       (writes wire values at an absolute index)
 * reader     BufferReader       (reads wire values at an absolute index)
 * vocabulary LengthPrefix       (width of a length prefix: BYTE, SHORT, INT, LONG)
 *            SocketAddressType  (address layout of the wire value)
 * </pre>
 */
package cn.coderule.common.io.buffer.codec;
