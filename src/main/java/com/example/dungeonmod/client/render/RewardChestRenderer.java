package com.example.dungeonmod.client.render;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders the reward chest as a vanilla single chest, WITHOUT relying on vanilla's
 * {@code ChestRenderer} (which requires the block to extend AbstractChestBlock).
 *
 * <p>We build the chest model from the vanilla {@code ModelLayers.CHEST} layer and
 * draw it with the vanilla "normal" chest texture, oriented by the block's FACING.
 */
public class RewardChestRenderer implements BlockEntityRenderer<RewardChestBlockEntity> {

    private static final Material NORMAL =
            new Material(Sheets.CHEST_SHEET, ResourceLocation.withDefaultNamespace("entity/chest/normal"));

    private final ModelPart lid;
    private final ModelPart bottom;
    private final ModelPart lock;

    public RewardChestRenderer(BlockEntityRendererProvider.Context ctx) {
        ModelPart root = ctx.bakeLayer(ModelLayers.CHEST);
        this.bottom = root.getChild("bottom");
        this.lid = root.getChild("lid");
        this.lock = root.getChild("lock");
    }

    @Override
    public void render(RewardChestBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        pose.pushPose();

        // Position + orient like a vanilla chest.
        float yRot = 0.0F;
        if (be.getLevel() != null) {
            BlockState state = be.getBlockState();
            Direction dir = state.hasProperty(HorizontalDirectionalBlock.FACING)
                    ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
            yRot = switch (dir) {
                case SOUTH -> 180.0F;
                case WEST  -> 90.0F;
                case EAST  -> -90.0F;
                default     -> 0.0F;
            };
        }
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-yRot));
        pose.translate(-0.5F, -0.5F, -0.5F);

        // Closed lid.
        this.lid.xRot = 0.0F;
        this.lock.xRot = 0.0F;

        VertexConsumer vc = NORMAL.buffer(buffers, net.minecraft.client.renderer.RenderType::entityCutout);
        this.bottom.render(pose, vc, packedLight, packedOverlay);
        this.lid.render(pose, vc, packedLight, packedOverlay);
        this.lock.render(pose, vc, packedLight, packedOverlay);

        pose.popPose();
    }
}
