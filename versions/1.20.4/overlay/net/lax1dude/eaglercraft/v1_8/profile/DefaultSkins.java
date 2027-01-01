/*
 * Copyright (c) 2022-2023 lax1dude, ayunami2000. All Rights Reserved.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 */

package net.lax1dude.eaglercraft.v1_8.profile;

import net.minecraft.resources.ResourceLocation;

/** The skins to pick from without a file: 1.20.4's own nine, all with the big arms. They come from the game's files. */
public enum DefaultSkins {

	STEVE(0, "Steve", "wide/steve"),
	ALEX(3, "Alex", "wide/alex"),
	ARI(4, "Ari", "wide/ari"),
	EFE(6, "Efe", "wide/efe"),
	KAI(8, "Kai", "wide/kai"),
	MAKENA(10, "Makena", "wide/makena"),
	NOOR(12, "Noor", "wide/noor"),
	SUNNY(14, "Sunny", "wide/sunny"),
	ZURI(16, "Zuri", "wide/zuri");

	/** What can be picked. */
	public static final DefaultSkins[] shown = values();
	/** By number. There were two of each once, for both arm sizes: both numbers are the same skin now. */
	public static final DefaultSkins[] defaultSkinsMap = new DefaultSkins[shown.length * 2];

	static {
		for (int i = 0; i < defaultSkinsMap.length; ++i) defaultSkinsMap[i] = shown[i >> 1];
	}

	public final int id;
	public final String name;
	public final ResourceLocation location;
	public final SkinModel model = SkinModel.STEVE;

	private DefaultSkins(int id, String name, String file) {
		this.id = id;
		this.name = name;
		this.location = new ResourceLocation("textures/entity/player/" + file + ".png");
	}

	public static DefaultSkins getSkinFromId(int id) {
		return id >= 0 && id < defaultSkinsMap.length ? defaultSkinsMap[id] : STEVE;
	}
}
