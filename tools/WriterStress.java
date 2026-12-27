import com.presentavio.AudioKt;
import com.presentavio.SessionWriter;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;

// Exercise the compiled app writer at its duration limit, without a microphone or Android runtime.
class WriterStress {
    static final int bytes = AudioKt.FRAME_BYTES, count = AudioKt.MAX_FRAMES;
    static void stamp(byte[] data, int frame) {
        Arrays.fill(data, (byte)frame);
        data[0] = (byte)(frame >> 16);
        data[1] = (byte)(frame >> 8);
    }
    public static void main(String[] args) throws Exception {
        Path path = Files.createTempFile("presentavio-", ".wav");
        byte[] data = new byte[bytes];
        try (RandomAccessFile file = new RandomAccessFile(path.toFile(), "rw")) {
            file.write(AudioKt.header(0));
            try (SessionWriter writer = new SessionWriter(file)) {
                for (int i = 0; i < count; i++) {
                    stamp(data, i);
                    writer.append(data);
                    if ((i + 1) % 100 == 0) {
                        // Pace the accelerated producer by actual disk progress.
                        long deadline = System.nanoTime() + 30_000_000_000L;
                        while (file.length() < 44L + (i + 1L) * bytes) {
                            writer.checkHealth();
                            if (System.nanoTime() > deadline) throw new IOException("No disk progress");
                            Thread.sleep(1);
                        }
                    }
                }
            }
            long length = file.length();
            file.seek(0);
            byte[] header = new byte[44];
            file.readFully(header);
            if (length != 44L + count * bytes || !Arrays.equals(header, AudioKt.header(count * bytes)))
                throw new IOException("Length or WAV header mismatch");
            byte[] actual = new byte[bytes];
            try (DataInputStream input = new DataInputStream(new BufferedInputStream(new FileInputStream(file.getFD())))) {
                for (int i = 0; i < count; i++) {
                    stamp(data, i);
                    input.readFully(actual);
                    if (!Arrays.equals(data, actual)) throw new IOException("Mismatch at frame " + i);
                }
            }
            System.out.printf("PASS frames=%d bytes=%d%n", count, length);
        } finally {
            Files.deleteIfExists(path);
        }
    }
}
