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

/** The skins to pick from without a file: 1.20.4's own nine, each for both arm sizes. They come from the game's files. */
public enum DefaultSkins {

	STEVE_WIDE(0, "Steve", "wide/steve", SkinModel.STEVE),
	STEVE_SLIM(1, "Steve (Slim)", "slim/steve", SkinModel.ALEX),
	ALEX_SLIM(2, "Alex", "slim/alex", SkinModel.ALEX),
	ALEX_WIDE(3, "Alex (Classic)", "wide/alex", SkinModel.STEVE),
	ARI_WIDE(4, "Ari", "wide/ari", SkinModel.STEVE),
	ARI_SLIM(5, "Ari (Slim)", "slim/ari", SkinModel.ALEX),
	EFE_WIDE(6, "Efe", "wide/efe", SkinModel.STEVE),
	EFE_SLIM(7, "Efe (Slim)", "slim/efe", SkinModel.ALEX),
	KAI_WIDE(8, "Kai", "wide/kai", SkinModel.STEVE),
	KAI_SLIM(9, "Kai (Slim)", "slim/kai", SkinModel.ALEX),
	MAKENA_WIDE(10, "Makena", "wide/makena", SkinModel.STEVE),
	MAKENA_SLIM(11, "Makena (Slim)", "slim/makena", SkinModel.ALEX),
	NOOR_WIDE(12, "Noor", "wide/noor", SkinModel.STEVE),
	NOOR_SLIM(13, "Noor (Slim)", "slim/noor", SkinModel.ALEX),
	SUNNY_WIDE(14, "Sunny", "wide/sunny", SkinModel.STEVE),
	SUNNY_SLIM(15, "Sunny (Slim)", "slim/sunny", SkinModel.ALEX),
	ZURI_WIDE(16, "Zuri", "wide/zuri", SkinModel.STEVE),
	ZURI_SLIM(17, "Zuri (Slim)", "slim/zuri", SkinModel.ALEX);

	public static final DefaultSkins[] defaultSkinsMap = values();

	public final int id;
	public final String name;
	public final ResourceLocation location;
	public final SkinModel model;

	private DefaultSkins(int id, String name, String file, SkinModel model) {
		this.id = id;
		this.name = name;
		this.location = new ResourceLocation("textures/entity/player/" + file + ".png");
		this.model = model;
	}

	public static DefaultSkins getSkinFromId(int id) {
		return id >= 0 && id < defaultSkinsMap.length ? defaultSkinsMap[id] : STEVE_WIDE;
	}
}
