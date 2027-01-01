package org.thunderdog.challegram.player;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Incrementally decodes the downloaded prefix of music files to PCM.
 * Ordinary music has no server-supplied waveform, so this analyzes the bytes
 * already available instead of waiting for the entire track to download.
 */
public final class DotAudioWaveformAnalyzer {
  private static final int BIN_COUNT = 96;
  private static final long MIN_PREFIX_BYTES = 65536L;
  private static final long PARTIAL_DECODE_TIMEOUT_MS = 12000L;
  private static final long COMPLETE_DECODE_TIMEOUT_MS = 45000L;
  private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
  private static final Handler MAIN = new Handler(Looper.getMainLooper());

  public interface Callback { void onComplete (byte[] samples); }

  private DotAudioWaveformAnalyzer () { }

  public static Future<?> request (Context context, String path, long durationMillis,
                                    long availablePrefixBytes, boolean complete, Callback callback) {
    final Context app = context.getApplicationContext();
    return EXECUTOR.submit(() -> {
      byte[] result = null;
      try {
        File source = new File(path);
        if (source.isFile() && source.length() > 0L) {
          long readableBytes = complete
            ? source.length()
            : Math.min(source.length(), Math.max(0L, availablePrefixBytes));
          if (complete || readableBytes >= MIN_PREFIX_BYTES) {
            File cache = complete ? getCacheFile(app, source, readableBytes, true) : null;
            result = cache != null ? readCache(cache) : null;
            if (result == null) {
              result = decode(source.getAbsolutePath(), durationMillis, readableBytes, complete);
              // Only complete waveforms are stable enough to cache.
              if (result != null && cache != null && !Thread.currentThread().isInterrupted()) {
                writeCache(cache, result);
              }
            }
          }
        }
      } catch (Throwable ignored) { }
      final byte[] completed = result;
      if (!Thread.currentThread().isInterrupted()) {
        MAIN.post(() -> callback.onComplete(completed));
      }
    });
  }

  private static File getCacheFile (Context context, File source, long availableBytes, boolean complete) throws Exception {
    String identity = source.getCanonicalPath() + "|" + source.length() + "|" +
      source.lastModified() + "|" + availableBytes + "|" + complete;
    byte[] digest = MessageDigest.getInstance("MD5").digest(identity.getBytes("UTF-8"));
    StringBuilder name = new StringBuilder(32);
    for (byte value : digest) name.append(String.format(java.util.Locale.US, "%02x", value & 0xff));
    File directory = new File(context.getCacheDir(), "dot-audio-waveforms");
    if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Unable to create waveform cache");
    return new File(directory, name + ".bin");
  }

  private static byte[] readCache (File file) {
    if (!file.isFile() || file.length() != BIN_COUNT) return null;
    byte[] data = new byte[BIN_COUNT];
    try (FileInputStream input = new FileInputStream(file)) {
      int offset = 0;
      while (offset < data.length) {
        int count = input.read(data, offset, data.length - offset);
        if (count < 0) return null;
        offset += count;
      }
      return data;
    } catch (IOException ignored) { return null; }
  }

  private static void writeCache (File file, byte[] data) {
    File temporary = new File(file.getParentFile(), file.getName() + ".tmp");
    try (FileOutputStream output = new FileOutputStream(temporary)) {
      output.write(data);
      output.flush();
      if (!temporary.renameTo(file)) temporary.delete();
    } catch (IOException ignored) { temporary.delete(); }
  }

  private static byte[] decode (String path, long durationMillis, long availableBytes, boolean complete) throws Exception {
    MediaExtractor extractor = new MediaExtractor();
    MediaCodec decoder = null;
    FileInputStream sourceStream = null;
    boolean started = false;
    try {
      if (complete) {
        extractor.setDataSource(path);
      } else {
        if (availableBytes < MIN_PREFIX_BYTES) return null;
        sourceStream = new FileInputStream(path);
        long boundedLength = Math.min(availableBytes, sourceStream.getChannel().size());
        if (boundedLength < MIN_PREFIX_BYTES) return null;
        // Restrict parsing to TDLib's contiguous downloaded prefix; never decode sparse holes.
        extractor.setDataSource(sourceStream.getFD(), 0L, boundedLength);
      }

      int audioTrack = -1;
      MediaFormat inputFormat = null;
      for (int i = 0; i < extractor.getTrackCount(); i++) {
        MediaFormat candidate = extractor.getTrackFormat(i);
        String candidateMime = candidate.getString(MediaFormat.KEY_MIME);
        if (candidateMime != null && candidateMime.startsWith("audio/")) {
          audioTrack = i;
          inputFormat = candidate;
          break;
        }
      }
      if (audioTrack < 0 || inputFormat == null) return null;

      String mime = inputFormat.getString(MediaFormat.KEY_MIME);
      long durationUs = durationMillis > 0L ? durationMillis * 1000L : 0L;
      if (durationUs <= 0L && inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
        durationUs = inputFormat.getLong(MediaFormat.KEY_DURATION);
      }

      extractor.selectTrack(audioTrack);
      decoder = MediaCodec.createDecoderByType(mime);
      decoder.configure(inputFormat, null, null, 0);
      decoder.start();
      started = true;

      double[] energy = new double[BIN_COUNT];
      long[] framesInBin = new long[BIN_COUNT];
      MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
      boolean inputDone = false;
      boolean outputDone = false;
      int sampleRate = inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)
        ? inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
      int channels = inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
        ? inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
      int encoding = AudioFormat.ENCODING_PCM_16BIT;
      long totalFrames = 0L;
      int idleIterations = 0;
      long deadline = SystemClock.elapsedRealtime() +
        (complete ? COMPLETE_DECODE_TIMEOUT_MS : PARTIAL_DECODE_TIMEOUT_MS);

      while (!outputDone) {
        if (Thread.currentThread().isInterrupted()) return null;
        if (SystemClock.elapsedRealtime() > deadline) {
          throw new IOException("PCM waveform decode deadline exceeded");
        }

        boolean madeProgress = false;
        if (!inputDone) {
          int inputIndex = decoder.dequeueInputBuffer(1000L);
          if (inputIndex >= 0) {
            ByteBuffer input = decoder.getInputBuffer(inputIndex);
            if (input == null) throw new IOException("Decoder input buffer unavailable");
            input.clear();
            int size = extractor.readSampleData(input, 0);
            if (size < 0) {
              decoder.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
              inputDone = true;
            } else {
              decoder.queueInputBuffer(inputIndex, 0, size, Math.max(0L, extractor.getSampleTime()), 0);
              extractor.advance();
            }
            madeProgress = true;
          }
        }

        int outputIndex = decoder.dequeueOutputBuffer(info, 1000L);
        if (outputIndex >= 0) {
          ByteBuffer output = decoder.getOutputBuffer(outputIndex);
          if (output != null && info.size > 0) {
            MediaFormat outputFormat = decoder.getOutputFormat();
            if (outputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
              sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            }
            if (outputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
              channels = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
              encoding = outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING);
            }

            int bytes = bytesPerSample(encoding);
            if (sampleRate <= 0 || channels <= 0 || bytes <= 0) {
              decoder.releaseOutputBuffer(outputIndex, false);
              return null;
            }

            ByteBuffer pcm = output.duplicate().order(ByteOrder.nativeOrder());
            pcm.position(info.offset);
            pcm.limit(info.offset + info.size);
            int frameSize = bytes * channels;
            int frameCount = pcm.remaining() / frameSize;
            long baseTime = info.presentationTimeUs >= 0L
              ? info.presentationTimeUs : totalFrames * 1000000L / sampleRate;

            for (int frame = 0; frame < frameCount; frame++) {
              double frameEnergy = 0.0;
              int offset = info.offset + frame * frameSize;
              for (int channel = 0; channel < channels; channel++) {
                double sample = readSample(pcm, offset + channel * bytes, encoding);
                frameEnergy += sample * sample;
              }
              long timeUs = baseTime + (long) frame * 1000000L / sampleRate;
              int bin = durationUs > 0L
                ? (int) Math.min(BIN_COUNT - 1, Math.max(0L, timeUs * BIN_COUNT / durationUs))
                : (int) Math.min(BIN_COUNT - 1,
                    totalFrames * BIN_COUNT / Math.max(1L, totalFrames + frameCount));
              energy[bin] += frameEnergy / channels;
              framesInBin[bin]++;
            }
            totalFrames += frameCount;
            madeProgress = true;
          }

          boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
          decoder.releaseOutputBuffer(outputIndex, false);
          outputDone = eos;
        } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          madeProgress = true;
        }

        if (madeProgress) {
          idleIterations = 0;
        } else if (++idleIterations > 12000) {
          throw new IOException("Audio decoder made no progress");
        }
      }

      double maxRms = 0.0;
      double[] rms = new double[BIN_COUNT];
      for (int i = 0; i < BIN_COUNT; i++) {
        if (framesInBin[i] > 0L) {
          rms[i] = Math.sqrt(energy[i] / framesInBin[i]);
          if (rms[i] > maxRms) maxRms = rms[i];
        }
      }
      if (maxRms <= 0.000001) return null;

      byte[] result = new byte[BIN_COUNT];
      for (int i = 0; i < BIN_COUNT; i++) {
        double normalized = Math.min(1.0, rms[i] / maxRms);
        result[i] = (byte) Math.round(Math.pow(normalized, 0.72) * 255.0);
      }
      return result;
    } finally {
      if (decoder != null) {
        if (started) try { decoder.stop(); } catch (Throwable ignored) { }
        try { decoder.release(); } catch (Throwable ignored) { }
      }
      try { extractor.release(); } catch (Throwable ignored) { }
      if (sourceStream != null) try { sourceStream.close(); } catch (IOException ignored) { }
    }
  }

  private static int bytesPerSample (int encoding) {
    if (encoding == AudioFormat.ENCODING_PCM_8BIT) return 1;
    if (encoding == AudioFormat.ENCODING_PCM_16BIT) return 2;
    if (encoding == AudioFormat.ENCODING_PCM_FLOAT) return 4;
    return 0;
  }

  private static double readSample (ByteBuffer data, int offset, int encoding) {
    if (encoding == AudioFormat.ENCODING_PCM_8BIT) return (data.get(offset) & 0xff) / 127.5 - 1.0;
    if (encoding == AudioFormat.ENCODING_PCM_FLOAT) return Math.max(-1.0, Math.min(1.0, data.getFloat(offset)));
    return data.getShort(offset) / 32768.0;
  }
}
