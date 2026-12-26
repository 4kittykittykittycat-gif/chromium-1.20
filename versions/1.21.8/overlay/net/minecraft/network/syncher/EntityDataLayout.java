package net.minecraft.network.syncher;

import java.util.HashMap;
import java.util.Map;

/**
 * How many synced values each entity class of 1.21.8 declares. Real Java always sets up a parent class before its
 * child, and the game counts on that to number the values. TeaVM may not, so numbers are worked out from this
 * table instead. They are part of protocol 772: a wrong one breaks every entity.
 * Made by scripts/dev/entity_layout.py, don't edit by hand.
 */
final class EntityDataLayout {
	private static final Map<String, Integer> COUNTS = new HashMap<>();
	private static final Map<Class<?>, Integer> USED = new HashMap<>();

	private EntityDataLayout() {
	}

	/** How many values an entity of this class has, with those of its parents. */
	static int count(Class<?> type) {
		int all = 0;
		for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
			all += COUNTS.getOrDefault(c.getName(), 0);
		}
		return all;
	}

	static synchronized int next(Class<?> type) {
		Integer declared = COUNTS.get(type.getName());
		int local = USED.getOrDefault(type, 0);
		if (declared == null || local >= declared) {
			throw new IllegalStateException("Entity data layout doesn't match for " + type.getName() + " value " + local);
		}
		USED.put(type, local + 1);
		int base = 0;
		for (Class<?> c = type.getSuperclass(); c != null && c != Object.class; c = c.getSuperclass()) {
			base += COUNTS.getOrDefault(c.getName(), 0);
		}
		return base + local;
	}

	static {
		COUNTS.put("net.minecraft.world.entity.AgeableMob", 1);
		COUNTS.put("net.minecraft.world.entity.AreaEffectCloud", 3);
		COUNTS.put("net.minecraft.world.entity.Display", 15);
		COUNTS.put("net.minecraft.world.entity.Display$BlockDisplay", 1);
		COUNTS.put("net.minecraft.world.entity.Display$ItemDisplay", 2);
		COUNTS.put("net.minecraft.world.entity.Display$TextDisplay", 5);
		COUNTS.put("net.minecraft.world.entity.Entity", 8);
		COUNTS.put("net.minecraft.world.entity.ExperienceOrb", 1);
		COUNTS.put("net.minecraft.world.entity.GlowSquid", 1);
		COUNTS.put("net.minecraft.world.entity.Interaction", 3);
		COUNTS.put("net.minecraft.world.entity.LivingEntity", 7);
		COUNTS.put("net.minecraft.world.entity.Mob", 1);
		COUNTS.put("net.minecraft.world.entity.OminousItemSpawner", 1);
		COUNTS.put("net.minecraft.world.entity.TamableAnimal", 2);
		COUNTS.put("net.minecraft.world.entity.ambient.Bat", 1);
		COUNTS.put("net.minecraft.world.entity.animal.AbstractFish", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Bee", 2);
		COUNTS.put("net.minecraft.world.entity.animal.Cat", 4);
		COUNTS.put("net.minecraft.world.entity.animal.Chicken", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Cow", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Dolphin", 2);
		COUNTS.put("net.minecraft.world.entity.animal.Fox", 4);
		COUNTS.put("net.minecraft.world.entity.animal.HappyGhast", 2);
		COUNTS.put("net.minecraft.world.entity.animal.IronGolem", 1);
		COUNTS.put("net.minecraft.world.entity.animal.MushroomCow", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Ocelot", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Panda", 6);
		COUNTS.put("net.minecraft.world.entity.animal.Parrot", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Pig", 2);
		COUNTS.put("net.minecraft.world.entity.animal.PolarBear", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Pufferfish", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Rabbit", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Salmon", 1);
		COUNTS.put("net.minecraft.world.entity.animal.SnowGolem", 1);
		COUNTS.put("net.minecraft.world.entity.animal.TropicalFish", 1);
		COUNTS.put("net.minecraft.world.entity.animal.Turtle", 2);
		COUNTS.put("net.minecraft.world.entity.animal.allay.Allay", 2);
		COUNTS.put("net.minecraft.world.entity.animal.armadillo.Armadillo", 1);
		COUNTS.put("net.minecraft.world.entity.animal.axolotl.Axolotl", 3);
		COUNTS.put("net.minecraft.world.entity.animal.camel.Camel", 2);
		COUNTS.put("net.minecraft.world.entity.animal.frog.Frog", 2);
		COUNTS.put("net.minecraft.world.entity.animal.goat.Goat", 3);
		COUNTS.put("net.minecraft.world.entity.animal.horse.AbstractChestedHorse", 1);
		COUNTS.put("net.minecraft.world.entity.animal.horse.AbstractHorse", 1);
		COUNTS.put("net.minecraft.world.entity.animal.horse.Horse", 1);
		COUNTS.put("net.minecraft.world.entity.animal.horse.Llama", 2);
		COUNTS.put("net.minecraft.world.entity.animal.sheep.Sheep", 1);
		COUNTS.put("net.minecraft.world.entity.animal.sniffer.Sniffer", 2);
		COUNTS.put("net.minecraft.world.entity.animal.wolf.Wolf", 5);
		COUNTS.put("net.minecraft.world.entity.boss.enderdragon.EndCrystal", 2);
		COUNTS.put("net.minecraft.world.entity.boss.enderdragon.EnderDragon", 1);
		COUNTS.put("net.minecraft.world.entity.boss.wither.WitherBoss", 4);
		COUNTS.put("net.minecraft.world.entity.decoration.ArmorStand", 7);
		COUNTS.put("net.minecraft.world.entity.decoration.HangingEntity", 1);
		COUNTS.put("net.minecraft.world.entity.decoration.ItemFrame", 2);
		COUNTS.put("net.minecraft.world.entity.decoration.Painting", 1);
		COUNTS.put("net.minecraft.world.entity.item.FallingBlockEntity", 1);
		COUNTS.put("net.minecraft.world.entity.item.ItemEntity", 1);
		COUNTS.put("net.minecraft.world.entity.item.PrimedTnt", 2);
		COUNTS.put("net.minecraft.world.entity.monster.Blaze", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Bogged", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Creeper", 3);
		COUNTS.put("net.minecraft.world.entity.monster.EnderMan", 3);
		COUNTS.put("net.minecraft.world.entity.monster.Ghast", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Guardian", 2);
		COUNTS.put("net.minecraft.world.entity.monster.Phantom", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Pillager", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Shulker", 3);
		COUNTS.put("net.minecraft.world.entity.monster.Skeleton", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Slime", 1);
		COUNTS.put("net.minecraft.world.entity.monster.SpellcasterIllager", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Spider", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Strider", 2);
		COUNTS.put("net.minecraft.world.entity.monster.Vex", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Witch", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Zoglin", 1);
		COUNTS.put("net.minecraft.world.entity.monster.Zombie", 3);
		COUNTS.put("net.minecraft.world.entity.monster.ZombieVillager", 2);
		COUNTS.put("net.minecraft.world.entity.monster.creaking.Creaking", 4);
		COUNTS.put("net.minecraft.world.entity.monster.hoglin.Hoglin", 1);
		COUNTS.put("net.minecraft.world.entity.monster.piglin.AbstractPiglin", 1);
		COUNTS.put("net.minecraft.world.entity.monster.piglin.Piglin", 3);
		COUNTS.put("net.minecraft.world.entity.monster.warden.Warden", 1);
		COUNTS.put("net.minecraft.world.entity.npc.AbstractVillager", 1);
		COUNTS.put("net.minecraft.world.entity.npc.Villager", 1);
		COUNTS.put("net.minecraft.world.entity.player.Player", 6);
		COUNTS.put("net.minecraft.world.entity.projectile.AbstractArrow", 3);
		COUNTS.put("net.minecraft.world.entity.projectile.Arrow", 1);
		COUNTS.put("net.minecraft.world.entity.projectile.EyeOfEnder", 1);
		COUNTS.put("net.minecraft.world.entity.projectile.Fireball", 1);
		COUNTS.put("net.minecraft.world.entity.projectile.FireworkRocketEntity", 3);
		COUNTS.put("net.minecraft.world.entity.projectile.FishingHook", 2);
		COUNTS.put("net.minecraft.world.entity.projectile.ThrowableItemProjectile", 1);
		COUNTS.put("net.minecraft.world.entity.projectile.ThrownTrident", 2);
		COUNTS.put("net.minecraft.world.entity.projectile.WitherSkull", 1);
		COUNTS.put("net.minecraft.world.entity.raid.Raider", 1);
		COUNTS.put("net.minecraft.world.entity.vehicle.AbstractBoat", 3);
		COUNTS.put("net.minecraft.world.entity.vehicle.AbstractMinecart", 2);
		COUNTS.put("net.minecraft.world.entity.vehicle.MinecartCommandBlock", 2);
		COUNTS.put("net.minecraft.world.entity.vehicle.MinecartFurnace", 1);
		COUNTS.put("net.minecraft.world.entity.vehicle.VehicleEntity", 3);
	}
}
