package net.paddedshaman.blazingbamboo.qa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.state.properties.BambooLeaves;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.paddedshaman.blazingbamboo.BlazingBamboo;
import net.paddedshaman.blazingbamboo.block.BBBlocks;
import net.paddedshaman.blazingbamboo.item.BBItems;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.paddedshaman.blazingbamboo.worldgen.BlazingBambooFeature;

public final class BambooRuleChecks {
    private BambooRuleChecks() {}

    public static void run(MinecraftServer server, boolean override) throws IOException {
        check(LegacyFuel.duration(new ItemStack(BBItems.BLAZING_BAMBOO_ITEM), RecipeType.SMELTING) == (override ? 325 : 800), "stalk fuel");
        check(LegacyFuel.duration(new ItemStack(BBItems.BLAZING_BAMBOO_BUNDLE), RecipeType.SMELTING) == (override ? 0 : 8000), "bundle fuel");
        check(LegacyFuel.duration(new ItemStack(BBBlocks.BLAZING_BAMBOO_PLANKS), RecipeType.SMELTING) == (override ? 99 : 0), "plank fuel");
        check(LegacyFuel.duration(new ItemStack(BBBlocks.BLAZING_BAMBOO_SLAB), RecipeType.SMELTING) == 0, "slab fuel");
        check(LegacyFuel.duration(new ItemStack(Items.FLINT), RecipeType.SMELTING) == (override ? 77 : 0), "new fuel");

        checkStonecutterYields(server);
        checkSignData();

        ServerLevel level = server.getLevel(Level.NETHER);
        check(level != null, "Nether available");
        check(hasPatch(level, Biomes.CRIMSON_FOREST) == !override, "crimson forest selection");
        check(hasPatch(level, Biomes.WARPED_FOREST) == override, "warped forest selection");
        BlockPos pos = new BlockPos(8, 190, 8);
        check(patchGrows(level, pos, Blocks.CRIMSON_NYLIUM) == !override, "crimson nylium placement");
        check(patchGrows(level, pos, Blocks.WARPED_NYLIUM) == override, "warped nylium placement");
        checkOffsetCrown(level, pos, override ? Blocks.WARPED_NYLIUM : Blocks.CRIMSON_NYLIUM);

        for (Block plant : new Block[]{BBBlocks.BLAZING_BAMBOO_SAPLING, BBBlocks.BLAZING_BAMBOO}) {
            check(growsOn(level, pos, plant, Blocks.PACKED_ICE) == override, "packed ice below " + plant);
            check(growsOn(level, pos, plant, Blocks.GOLD_BLOCK) == !override, "gold below " + plant);
            check(expiresBeside(level, pos, plant, Blocks.WATER) == !override, "water beside " + plant);
            check(expiresBeside(level, pos, plant, Blocks.GLASS) == override, "glass beside " + plant);
        }
        var bundle = BBBlocks.BLAZING_BAMBOO_BUNDLE.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        level.setBlock(pos, bundle, 2);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        Player player = new Player(level, pos, 0f, new GameProfile(UUID.randomUUID(), "BambooCheck")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
        };
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        axe.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        var stripped = level.getBlockState(pos);
        check(stripped.is(override ? Blocks.STRIPPED_BIRCH_LOG : BBBlocks.STRIPPED_BLAZING_BAMBOO_BUNDLE)
                && stripped.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X, "stripped result and axis");
        Files.writeString(Path.of("bamboo-rules.passed"), override ? "override" : "defaults");
    }

    private static void checkStonecutterYields(MinecraftServer server) {
        int[] yields = new int[5];
        for (var holder : server.getRecipeManager().getRecipes()) {
            if (holder.id().getNamespace().equals(BlazingBamboo.MOD_ID)
                    && holder.value() instanceof net.minecraft.world.item.crafting.StonecutterRecipe recipe) {
                yields[recipe.getResultItem(server.registryAccess()).getCount()]++;
            }
        }
        check(yields[1] == 13 && yields[2] == 14 && yields[4] == 4,
                "stonecutter yields " + java.util.Arrays.toString(yields));
    }

    private static void checkSignData() {
        check(new net.paddedshaman.blazingbamboo.block.entity.BBSignBlockEntity(BlockPos.ZERO, BBBlocks.BLAZING_BAMBOO_SIGN.defaultBlockState()).onlyOpCanSetNbt(), "sign data needs an operator");
        check(new net.paddedshaman.blazingbamboo.block.entity.BBHangingSignBlockEntity(BlockPos.ZERO, BBBlocks.BLAZING_BAMBOO_HANGING_SIGN.defaultBlockState()).onlyOpCanSetNbt(), "hanging sign data needs an operator");
    }

    private static boolean hasPatch(ServerLevel level, ResourceKey<Biome> biome) {
        var key = ResourceKey.create(Registries.PLACED_FEATURE, BlazingBamboo.id("blazing_bamboo_placed"));
        var settings = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome).value().getGenerationSettings();
        return settings.features().stream().anyMatch(step -> step.stream().anyMatch(feature -> feature.is(key)));
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, -2, -1), pos.offset(1, 16, 1))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static boolean patchGrows(ServerLevel level, BlockPos pos, Block soil) {
        clear(level, pos);
        level.setBlock(pos.below(), soil.defaultBlockState(), 2);
        var feature = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getHolderOrThrow(
                ResourceKey.create(Registries.PLACED_FEATURE, BlazingBamboo.id("blazing_bamboo_placed")));
        var patch = new ConfiguredFeature<>(new BlazingBambooFeature(RandomPatchConfiguration.CODEC),
                new RandomPatchConfiguration(1, 0, 0, feature));
        boolean placed = patch.place(level, level.getChunkSource().getGenerator(), RandomSource.create(0), pos);
        check(placed == level.getBlockState(pos).is(BBBlocks.BLAZING_BAMBOO), "Success requires a planted stem");
        return placed;
    }

    private static void checkOffsetCrown(ServerLevel level, BlockPos origin, Block soil) {
        // Replay the feature's offset draws and choose a negative offset so a patch-relative height fails.
        long seed = 0;
        int offset;
        do {
            RandomSource offsets = RandomSource.create(seed++);
            offsets.nextInt(1);
            offsets.nextInt(1);
            offset = offsets.nextInt(5) - offsets.nextInt(5);
        } while (offset >= 0);
        BlockPos base = origin.above(offset);
        clear(level, base);
        level.setBlock(base.below(), soil.defaultBlockState(), 2);
        level.setBlock(base.above(3), Blocks.STONE.defaultBlockState(), 2);
        var feature = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getHolderOrThrow(
                ResourceKey.create(Registries.PLACED_FEATURE, BlazingBamboo.id("blazing_bamboo_placed")));
        var patch = new ConfiguredFeature<>(new BlazingBambooFeature(RandomPatchConfiguration.CODEC),
                new RandomPatchConfiguration(1, 0, 4, feature));
        check(patch.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed - 1), origin),
                "Planted an offset stem");
        check(level.getBlockState(base.above(3)).is(Blocks.STONE), "Solid ceiling survived");
        check(level.getBlockState(base).getValue(BambooStalkBlock.LEAVES) == BambooLeaves.SMALL,
                "Bottom crown leaf uses actual stem height");
        check(level.getBlockState(base.above()).getValue(BambooStalkBlock.LEAVES) == BambooLeaves.LARGE,
                "Middle crown leaf");
        check(level.getBlockState(base.above(2)).getValue(BambooStalkBlock.STAGE) == 1, "Crown ends below ceiling");
    }

    private static boolean growsOn(ServerLevel level, BlockPos pos, Block plant, Block substrate) {
        clear(level, pos);
        level.setBlock(pos.below(2), substrate.defaultBlockState(), 2);
        level.setBlock(pos.below(), Blocks.CRIMSON_NYLIUM.defaultBlockState(), 2);
        level.setBlock(pos, plant.defaultBlockState(), 2);
        level.getBlockState(pos).randomTick(level, pos, RandomSource.create(0));
        return level.getBlockState(pos.above()).is(BBBlocks.BLAZING_BAMBOO);
    }

    private static boolean expiresBeside(ServerLevel level, BlockPos pos, Block plant, Block neighbor) {
        clear(level, pos);
        level.setBlock(pos.below(), Blocks.CRIMSON_NYLIUM.defaultBlockState(), 2);
        level.setBlock(pos.east(), neighbor.defaultBlockState(), 2);
        level.setBlock(pos, plant.defaultBlockState(), 2);
        level.getBlockState(pos).randomTick(level, pos, RandomSource.create(0));
        return level.getBlockState(pos).is(plant == BBBlocks.BLAZING_BAMBOO ? BBBlocks.DEAD_BAMBOO : BBBlocks.DEAD_BAMBOO_SAPLING);
    }

    private static void check(boolean success, String label) {
        if (!success) throw new AssertionError(label);
    }
}
