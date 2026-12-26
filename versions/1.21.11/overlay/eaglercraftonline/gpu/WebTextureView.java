package eaglercraftonline.gpu;

import com.mojang.blaze3d.textures.GpuTextureView;

final class WebTextureView extends GpuTextureView {
	private boolean closed;

	WebTextureView(WebTexture texture, int base, int levels) {
		super(texture, base, levels);
		texture.view(1);
	}

	@Override
	public WebTexture texture() {
		return (WebTexture)super.texture();
	}

	@Override
	public boolean isClosed() {
		return this.closed;
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			this.texture().view(-1);
		}
	}
}
