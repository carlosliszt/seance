/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.io;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Sends and receives packets of a server running on this computer. No other address is accepted.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Connection implements Closeable {

    /**
     * A packet that arrived.
     */
    public record Packet(int id, PacketReader data) {
    }

    private final Socket socket = new Socket();
    private final DataInputStream in;
    private final OutputStream out;
    private volatile int threshold = -1;

    public Connection(int port, int timeoutMillis) throws IOException {
        try {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), timeoutMillis);
            socket.setTcpNoDelay(true);
            in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            out = socket.getOutputStream();
        } catch (IOException exception) {
            socket.close();
            throw exception;
        }
    }

    /**
     * Compresses packets with at least this size. Negative turns the compression off.
     */
    public void setCompression(int threshold) {
        this.threshold = threshold;
    }

    /**
     * Longest wait for a packet, or 0 for no limit.
     */
    public void setTimeout(int millis) throws IOException {
        socket.setSoTimeout(millis);
    }

    public Packet receive() throws IOException {
        byte[] frame = new byte[varInt(in)];
        in.readFully(frame);
        if (threshold >= 0) {
            PacketReader reader = new PacketReader(frame);
            int size = reader.varInt();
            frame = reader.rest();
            if (size > 0) frame = inflate(frame, size);
        }
        PacketReader data = new PacketReader(frame);
        return new Packet(data.varInt(), data);
    }

    public synchronized void send(int id, PacketWriter data) {
        byte[] body = new PacketWriter().varInt(id).bytes(data.toByteArray()).toByteArray();
        int limit = threshold;
        if (limit >= 0) {
            boolean compress = body.length >= limit;
            body = new PacketWriter().varInt(compress ? body.length : 0).bytes(compress ? deflate(body) : body).toByteArray();
        }
        try {
            out.write(new PacketWriter().varInt(body.length).bytes(body).toByteArray());
            out.flush();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static int varInt(InputStream in) throws IOException {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int next = in.read();
            if (next < 0) throw new EOFException("The server closed the connection");
            value |= (next & 0x7F) << shift;
            if (next < 0x80) return value;
        }
        throw new IOException("VarInt with more than 5 bytes");
    }

    private static byte[] inflate(byte[] bytes, int size) throws IOException {
        try (InputStream stream = new InflaterInputStream(new ByteArrayInputStream(bytes))) {
            return stream.readNBytes(size);
        }
    }

    private static byte[] deflate(byte[] bytes) {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        Deflater deflater = new Deflater();
        try (OutputStream stream = new DeflaterOutputStream(result, deflater)) {
            stream.write(bytes);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            deflater.end();
        }
        return result.toByteArray();
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // Already closed
        }
    }
}
