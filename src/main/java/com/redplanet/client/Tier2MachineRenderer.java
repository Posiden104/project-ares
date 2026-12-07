package com.redplanet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redplanet.RedPlanet;
import com.redplanet.machine.fabricator.FabricatingRecipe;
import com.redplanet.machine.fabricator.FabricatorPlanner;
import com.redplanet.machine.tier2.AssemblerBlockEntity;
import com.redplanet.machine.tier2.LongMachineBlock;
import com.redplanet.machine.tier2.MillBlock;
import com.redplanet.machine.tier2.MillBlockEntity;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The moving parts of the tier 2 machines (docs/tier2-machines.md), drawn over their static models.
 *
 * <ul>
 *   <li>Precision assembler: the gantry sweeps the bed while it works and drifts to a stop when it
 *       does not; a laser runs from the print head to the bed; the item at the head of the queue
 *       sits on the bed.
 *   <li>Reclamation mill: the crusher rollers turn against each other and the flywheel spins, both
 *       spinning up when it starts and running down when it stops.
 * </ul>
 *
 * <p>The part models are built facing north, in the head block's space (tools/gen_tier2.py); the
 * pose is turned to the machine's facing about the head's centre.
 */
public final class Tier2MachineRenderer {
    public static final ModelResourceLocation GANTRY = part("assembler_gantry");
    public static final ModelResourceLocation BEAM = part("assembler_beam");
    public static final ModelResourceLocation ROLLER = part("reclamation_mill_roller");
    public static final ModelResourceLocation FLYWHEEL = part("reclamation_mill_flywheel");

    private Tier2MachineRenderer() {
    }

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(RedPlanet.id("block/" + name));
    }

    /**
     * How far along a machine's animation is: a phase that only advances while it works, at a speed
     * that eases up when it starts and down when it stops. Kept per machine on the client, by wall
     * clock, so it runs smoothly between ticks.
     */
    static final class Motion {
        double phase;
        double speed;
        long last = Util.getMillis();

        /** Advances and returns the phase; {@code rate} is the full speed in phase units a second. */
        double advance(boolean working, double rate, double ease) {
            long now = Util.getMillis();
            double dt = Math.min(0.25, (now - last) / 1000.0);
            last = now;
            double target = working ? rate : 0.0;
            speed += (target - speed) * Math.min(1.0, dt * ease);
            phase += speed * dt;
            return phase;
        }
    }

    /** Turns the pose from the head block's corner to the machine's facing, about the head's centre. */
    static void face(PoseStack pose, BlockState state) {
        int yRot = ((int) state.getValue(LongMachineBlock.FACING).toYRot() + 180) % 360;
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-yRot));
        pose.translate(-0.5, 0.0, -0.5);
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, BlockState state, ModelResourceLocation where,
            int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(where);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                state, model, 1.0F, 1.0F, 1.0F, light, overlay, ModelData.EMPTY, Sheets.cutoutBlockSheet());
    }

    /** Both blocks, and the parts that swing out over them. */
    static AABB bounds(BlockEntity machine) {
        return new AABB(machine.getBlockPos()).inflate(1.5);
    }

    public static final class Assembler implements BlockEntityRenderer<AssemblerBlockEntity> {
        /** Half the gantry's travel, in pixels either side of the middle of the bed. */
        private static final double TRAVEL = 11.0;
        private final Map<AssemblerBlockEntity, Motion> motions = new WeakHashMap<>();

        public Assembler(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(AssemblerBlockEntity machine, float partialTick, PoseStack pose, MultiBufferSource buffers,
                int light, int overlay) {
            BlockState state = machine.getBlockState();
            if (!(state.getBlock() instanceof LongMachineBlock)) {
                return;
            }
            boolean working = state.getValue(com.redplanet.machine.tier2.AssemblerBlock.ACTIVE);
            Motion motion = motions.computeIfAbsent(machine, m -> new Motion());
            // Starts parked over the head end; sweeps the bed at about a pass every two seconds.
            double phase = motion.advance(working, 1.6, 3.0);
            double x = Math.cos(phase) * TRAVEL;

            pose.pushPose();
            face(pose, state);

            // The item being made, flat on the bed in the middle.
            ItemStack making = making(machine);
            if (!making.isEmpty()) {
                pose.pushPose();
                pose.translate(0.0, 9.05 / 16.0, 6.0 / 16.0);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.4F, 0.4F, 0.4F);
                Minecraft.getInstance().getItemRenderer().renderStatic(making, ItemDisplayContext.FIXED, light,
                        OverlayTexture.NO_OVERLAY, pose, buffers, machine.getLevel(), (int) machine.getBlockPos().asLong());
                pose.popPose();
            }

            pose.pushPose();
            pose.translate(x / 16.0, 0.0, 0.0);
            draw(pose, buffers, state, GANTRY, light, overlay);
            if (working && motion.speed > 0.8) {
                // A flicker, so the beam reads as a laser rather than a rod.
                long t = Util.getMillis();
                if ((t / 60) % 7 != 0) {
                    draw(pose, buffers, state, BEAM, LightTexture.FULL_BRIGHT, overlay);
                }
            }
            pose.popPose();

            pose.popPose();
        }

        /** The result of the craft at the head of the queue, from what the server syncs. */
        private static ItemStack making(AssemblerBlockEntity machine) {
            if (machine.queue().isEmpty() || machine.getLevel() == null) {
                return ItemStack.EMPTY;
            }
            FabricatingRecipe recipe = FabricatorPlanner.lookup(machine.getLevel().getRecipeManager(),
                    machine.queue().get(0).recipe());
            return recipe == null ? ItemStack.EMPTY : recipe.result();
        }

        @Override
        public AABB getRenderBoundingBox(AssemblerBlockEntity machine) {
            return bounds(machine);
        }
    }

    public static final class Mill implements BlockEntityRenderer<MillBlockEntity> {
        private final Map<MillBlockEntity, Motion> motions = new WeakHashMap<>();

        public Mill(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(MillBlockEntity machine, float partialTick, PoseStack pose, MultiBufferSource buffers,
                int light, int overlay) {
            BlockState state = machine.getBlockState();
            if (!(state.getBlock() instanceof LongMachineBlock)) {
                return;
            }
            boolean working = state.getValue(MillBlock.ACTIVE);
            // Degrees: the rollers turn at a full turn a second; the flywheel runs down slowly.
            double angle = motions.computeIfAbsent(machine, m -> new Motion()).advance(working, 360.0, 1.2);

            pose.pushPose();
            face(pose, state);

            // Two rollers in the hopper, turning inwards against each other.
            for (int i = 0; i < 2; i++) {
                pose.pushPose();
                pose.translate(0.0, 11.5 / 16.0, (i == 0 ? 6.0 : 10.0) / 16.0);
                pose.mulPose(Axis.XP.rotationDegrees((float) ((i == 0 ? angle : -angle) + i * 45.0)));
                draw(pose, buffers, state, ROLLER, light, overlay);
                pose.popPose();
            }

            // The flywheel, on the tail's axle: one block west of the head, while facing north.
            pose.pushPose();
            pose.translate(-1.0, 9.0 / 16.0, 8.0 / 16.0);
            pose.mulPose(Axis.XP.rotationDegrees((float) (angle * 0.6)));
            draw(pose, buffers, state, FLYWHEEL, light, overlay);
            pose.popPose();

            pose.popPose();
        }

        @Override
        public AABB getRenderBoundingBox(MillBlockEntity machine) {
            return bounds(machine);
        }
    }
}
