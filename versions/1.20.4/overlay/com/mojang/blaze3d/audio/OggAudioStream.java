package com.mojang.blaze3d.audio;

import com.jcraft.jogg.Packet;
import com.jcraft.jogg.Page;
import com.jcraft.jogg.StreamState;
import com.jcraft.jogg.SyncState;
import com.jcraft.jorbis.Block;
import com.jcraft.jorbis.Comment;
import com.jcraft.jorbis.DspState;
import com.jcraft.jorbis.Info;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;

/**
 * Our own Ogg Vorbis stream, on the plain Java decoder JOrbis. The game's class uses a native library.
 * Output is 16 bit little endian PCM.
 */
public class OggAudioStream implements AudioStream {

	private static final int READ_SIZE = 8192;

	private final InputStream input;
	private final SyncState sync = new SyncState();
	private final StreamState stream = new StreamState();
	private final Page page = new Page();
	private final Packet packet = new Packet();
	private final Info info = new Info();
	private final DspState dsp = new DspState();
	private final Block block = new Block(this.dsp);
	private final AudioFormat format;
	private boolean ended;
	/** Decoded samples not handed out yet. */
	private byte[] pcm = new byte[READ_SIZE * 2];
	private int pcmLength;
	private long framesDecoded;
	/** The last page says how long the sound really is, so padding after it is dropped. */
	private long framesTotal = Long.MAX_VALUE;

	public OggAudioStream(InputStream input) throws IOException {
		this.input = input;
		Comment comment = new Comment();
		if (!this.nextPage()) {
			throw new IOException("Not an Ogg file");
		}
		this.stream.init(this.page.serialno());
		this.stream.pagein(this.page);
		for (int i = 0; i < 3; i++) {
			if (!this.nextPacket() || this.info.synthesis_headerin(comment, this.packet) < 0) {
				throw new IOException("Broken Vorbis header");
			}
		}
		this.dsp.synthesis_init(this.info);
		this.block.init(this.dsp);
		this.format = new AudioFormat(this.info.rate, 16, this.info.channels, true, false);
	}

	private boolean nextPage() throws IOException {
		while (true) {
			int r = this.sync.pageout(this.page);
			if (r == 1) {
				if (this.page.eos() != 0) {
					this.framesTotal = this.page.granulepos();
				}
				return true;
			}
			if (r < 0) {
				continue; // skipped damaged bytes, look for the next page
			}
			int at = this.sync.buffer(READ_SIZE);
			int n = this.input.read(this.sync.data, at, READ_SIZE);
			if (n <= 0) {
				return false;
			}
			this.sync.wrote(n);
		}
	}

	private boolean nextPacket() throws IOException {
		while (true) {
			int r = this.stream.packetout(this.packet);
			if (r == 1) {
				return true;
			}
			if (r == 0) {
				if (!this.nextPage()) {
					return false;
				}
				this.stream.pagein(this.page);
			}
		}
	}

	private boolean decodePacket() throws IOException {
		if (this.ended || !this.nextPacket()) {
			this.ended = true;
			return false;
		}
		if (this.block.synthesis(this.packet) == 0) {
			this.dsp.synthesis_blockin(this.block);
		}
		int channels = this.info.channels;
		float[][][] out = new float[1][][];
		int[] offsets = new int[channels];
		int n;
		while ((n = this.dsp.synthesis_pcmout(out, offsets)) > 0) {
			int keep = (int) Math.max(0L, Math.min(n, this.framesTotal - this.framesDecoded));
			this.framesDecoded += n;
			int bytes = keep * channels * 2;
			if (this.pcmLength + bytes > this.pcm.length) {
				this.pcm = Arrays.copyOf(this.pcm, Math.max(this.pcm.length * 2, this.pcmLength + bytes));
			}
			int p = this.pcmLength;
			for (int i = 0; i < keep; i++) {
				for (int c = 0; c < channels; c++) {
					int v = (int) (out[0][c][offsets[c] + i] * 32767.0F);
					v = v > 32767 ? 32767 : v < -32768 ? -32768 : v;
					this.pcm[p++] = (byte) v;
					this.pcm[p++] = (byte) (v >> 8);
				}
			}
			this.pcmLength = p;
			this.dsp.synthesis_read(n);
		}
		return true;
	}

	private ByteBuffer take(int max) {
		int n = Math.min(max, this.pcmLength);
		ByteBuffer b = ByteBuffer.allocateDirect(n).order(ByteOrder.LITTLE_ENDIAN);
		b.put(this.pcm, 0, n).flip();
		this.pcmLength -= n;
		System.arraycopy(this.pcm, n, this.pcm, 0, this.pcmLength);
		return b;
	}

	@Override
	public AudioFormat getFormat() {
		return this.format;
	}

	@Override
	public ByteBuffer read(int size) throws IOException {
		while (this.pcmLength < size && this.decodePacket()) {
		}
		int frame = this.info.channels * 2;
		return this.take(Math.max(frame, size / frame * frame));
	}

	public ByteBuffer readAll() throws IOException {
		while (this.decodePacket()) {
		}
		return this.take(this.pcmLength);
	}

	@Override
	public void close() throws IOException {
		this.input.close();
	}
}
