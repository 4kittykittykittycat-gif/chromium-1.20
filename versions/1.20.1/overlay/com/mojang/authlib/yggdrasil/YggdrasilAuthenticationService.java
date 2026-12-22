package com.mojang.authlib.yggdrasil;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.HttpAuthenticationService;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.exceptions.InsufficientPrivilegesException;
import com.mojang.authlib.exceptions.InvalidCredentialsException;
import com.mojang.authlib.exceptions.UserBannedException;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.properties.Property;
import java.net.InetAddress;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.lax1dude.eaglercraft.v1_8.minecraft.WispTcp;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Same name and methods as the login library's class, written new for the browser. It never contacts Mojang: the page
 * only talks to our own servers. Joining a server that checks accounts goes through our account server.
 */
public class YggdrasilAuthenticationService extends HttpAuthenticationService {

	private static final Logger LOGGER = LoggerFactory.getLogger(YggdrasilAuthenticationService.class);

	public YggdrasilAuthenticationService(Proxy proxy) {
		super(proxy);
	}

	public MinecraftSessionService createMinecraftSessionService() {
		return new Session();
	}

	public GameProfileRepository createProfileRepository() {
		return (names, agent, callback) -> {
			// what a server without account checks does: the same made-up id for the same name every time
			for (String name : names) {
				callback.onProfileLookupSucceeded(new GameProfile(offlineId(name), name));
			}
		};
	}

	@Override
	public com.mojang.authlib.UserAuthentication createUserAuthentication(com.mojang.authlib.Agent agent) {
		throw new UnsupportedOperationException("Signing in with a password is long gone");
	}

	public UserApiService createUserApiService(String accessToken) throws AuthenticationException {
		return UserApiService.OFFLINE;
	}

	public ServicesKeySet getServicesKeySet() {
		return ServicesKeySet.EMPTY;
	}

	private static UUID offlineId(String name) {
		return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
	}

	private static final class Session implements MinecraftSessionService {

		@Override
		public void joinServer(GameProfile profile, String accessToken, String serverId) throws AuthenticationException {
			String answer;
			try {
				answer = WispTcp.join(serverId);
			} catch (InterruptedException e) {
				throw new AuthenticationUnavailableException(e);
			}
			switch (answer) {
				case "" -> {
				}
				case "signin" -> throw new InvalidCredentialsException("This server needs a Microsoft account");
				case "privileges" -> throw new InsufficientPrivilegesException();
				case "banned" -> throw new UserBannedException();
				default -> throw new AuthenticationUnavailableException();
			}
		}

		@Nullable
		@Override
		public GameProfile hasJoinedServer(GameProfile profile, String serverId, InetAddress address) throws AuthenticationUnavailableException {
			return null;
		}

		@Override
		public Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> getTextures(GameProfile profile, boolean secure) {
			Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> all = new HashMap<>();
			for (Property p : profile.getProperties().get("textures")) {
				try {
					String json = new String(Base64.getDecoder().decode(p.getValue()), StandardCharsets.UTF_8);
					JsonObject textures = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures");
					for (MinecraftProfileTexture.Type type : MinecraftProfileTexture.Type.values()) {
						MinecraftProfileTexture t = textures == null ? null : read(textures, type.name());
						if (t != null) {
							all.put(type, t);
						}
					}
				} catch (RuntimeException e) {
					LOGGER.warn("A player's skin data is not readable: {}", e.toString());
				}
				break;
			}
			return all;
		}

		@Nullable
		private static MinecraftProfileTexture read(JsonObject textures, String type) {
			JsonObject t = textures.getAsJsonObject(type);
			JsonElement url = t == null ? null : t.get("url");
			// only Mojang's own skin files, like the original's check, so a server can't make players load any address
			if (url == null || !url.getAsString().matches("https?://textures\\.minecraft\\.net/texture/[0-9a-fA-F]+")) {
				return null;
			}
			Map<String, String> metadata = new HashMap<>();
			if (t.has("metadata")) {
				for (Map.Entry<String, JsonElement> e : t.getAsJsonObject("metadata").entrySet()) {
					metadata.put(e.getKey(), e.getValue().getAsString());
				}
			}
			return new MinecraftProfileTexture(url.getAsString(), metadata);
		}

		@Override
		public GameProfile fillProfileProperties(GameProfile profile, boolean secure) {
			return profile;
		}

		@Override
		public String getSecurePropertyValue(Property property) {
			return property.getValue();
		}
	}
}
