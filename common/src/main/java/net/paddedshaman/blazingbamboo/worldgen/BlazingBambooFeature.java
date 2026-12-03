package net.paddedshaman.blazingbamboo.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.paddedshaman.blazingbamboo.util.BBTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BambooLeaves;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.paddedshaman.blazingbamboo.block.BBBlocks;

public class BlazingBambooFeature extends Feature<RandomPatchConfiguration> {
    private static final BlockState BAMBOO_TRUNK = BBBlocks.BLAZING_BAMBOO.defaultBlockState().setValue(BambooStalkBlock.AGE, 1).setValue(BambooStalkBlock.LEAVES, BambooLeaves.NONE).setValue(BambooStalkBlock.STAGE, 0);
    private static final BlockState BAMBOO_FINAL_LARGE = BAMBOO_TRUNK.setValue(BambooStalkBlock.LEAVES, BambooLeaves.LARGE).setValue(BambooStalkBlock.STAGE, 1);
    private static final BlockState BAMBOO_TOP_LARGE = BAMBOO_TRUNK.setValue(BambooStalkBlock.LEAVES, BambooLeaves.LARGE);
    private static final BlockState BAMBOO_TOP_SMALL = BAMBOO_TRUNK.setValue(BambooStalkBlock.LEAVES, BambooLeaves.SMALL);

    public BlazingBambooFeature(Codec<RandomPatchConfiguration> pCodec) {
        super(pCodec);
    }

    public boolean place(FeaturePlaceContext<RandomPatchConfiguration> context) {
        RandomPatchConfiguration config = context.config();
        RandomSource randomOffset = context.random();
        int xzConfig = config.xzSpread() + 1;
        int yConfig = config.ySpread() + 1;
        int plantedStems = 0;
        BlockPos pos = context.origin();
        WorldGenLevel level = context.level();
        RandomSource randomHeight = context.random();
        BlockPos.MutableBlockPos mutablePos = pos.mutable();
        for (int i = 0; i < config.tries(); ++i) {
            mutablePos.setWithOffset(pos,
                    randomOffset.nextInt(xzConfig) - randomOffset.nextInt(xzConfig),
                    randomOffset.nextInt(yConfig) - randomOffset.nextInt(yConfig),
                    randomOffset.nextInt(xzConfig) - randomOffset.nextInt(xzConfig));
            if (!level.isEmptyBlock(mutablePos)
                    || !BAMBOO_TRUNK.canSurvive(level, mutablePos)
                    || !level.getBlockState(mutablePos.below()).is(BBTags.Blocks.PATCH_SOIL)) {
                continue;
            }

            int height = randomHeight.nextInt(8) + 5;
            int placed = 0;
            while (placed < height && level.isEmptyBlock(mutablePos)
                    && level.setBlock(mutablePos, BAMBOO_TRUNK, 2)) {
                placed++;
                mutablePos.move(Direction.UP);
            }
            if (placed >= 3) {
                level.setBlock(mutablePos.move(Direction.DOWN), BAMBOO_FINAL_LARGE, 2);
                level.setBlock(mutablePos.move(Direction.DOWN), BAMBOO_TOP_LARGE, 2);
                level.setBlock(mutablePos.move(Direction.DOWN), BAMBOO_TOP_SMALL, 2);
            }
            if (placed > 0) {
                plantedStems++;
            }
        }

        return plantedStems > 0;
    }
}
