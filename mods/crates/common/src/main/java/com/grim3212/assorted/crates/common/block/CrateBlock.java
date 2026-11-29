package com.grim3212.assorted.crates.common.block;

import com.grim3212.assorted.lib.core.block.IBlockOnPlayerBreak;
import com.grim3212.assorted.lib.core.inventory.INamed;
import com.grim3212.assorted.lib.core.inventory.locking.ILockable;
import com.grim3212.assorted.lib.core.inventory.locking.StorageUtil;
import com.grim3212.assorted.lib.platform.Services;
import com.grim3212.assorted.lib.core.inventory.locking.StorageAccessUtil;
import com.grim3212.assorted.crates.api.Wood;
import com.grim3212.assorted.crates.api.crates.CrateLayout;
import com.grim3212.assorted.crates.api.crates.ICrateSystem;
import com.grim3212.assorted.crates.common.block.blockentity.CrateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class CrateBlock extends Block implements IBlockOnPlayerBreak, EntityBlock, ICrateSystem {

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Which way a player faces to read a floor or ceiling crate the right way up. North on a wall crate. */
    public static final DirectionProperty ROTATION = DirectionProperty.create("rotation", Direction.Plane.HORIZONTAL);

    /** A crate holding items takes at least ten ticks to break from its front, whatever the tool. */
    public static final float MAX_FILLED_DESTROY_PROGRESS = 0.1F;

    private final CrateLayout layout;
    private final Wood type;

    private static final VoxelShape TOP_SHAPE = Block.box(0.0D, 14.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape INSIDE_SHAPE = Block.box(1.0D, 2.0D, 1.0D, 14.0D, 14.0D, 14.0D);
    private static final VoxelShape BOTTOM_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 2.0D, 16.0D);
    private static final VoxelShape SIDE_1 = Block.box(0.0D, 2.0D, 14.0D, 2.0D, 14.0D, 16.0D);
    private static final VoxelShape SIDE_2 = Block.box(0.0D, 2.0D, 0.0D, 2.0D, 14.0D, 2.0D);
    private static final VoxelShape SIDE_3 = Block.box(14.0D, 2.0D, 14.0D, 16.0D, 14.0D, 16.0D);
    private static final VoxelShape SIDE_4 = Block.box(14.0D, 2.0D, 0.0D, 16.0D, 14.0D, 2.0D);
    public static final VoxelShape FINAL_SHAPE = Shapes.or(TOP_SHAPE, INSIDE_SHAPE, BOTTOM_SHAPE, SIDE_1, SIDE_2, SIDE_3, SIDE_4);

    private static final VoxelShape TOP_VERTICAL_SHAPE = Block.box(0.0D, 0.0D, 14.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape INSIDE_VERTICAL_SHAPE = Block.box(1.0D, 1.0D, 1.0D, 14.0D, 14.0D, 14.0D);
    private static final VoxelShape BOTTOM_VERTICAL_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 2.0D);
    private static final VoxelShape SIDE_VERTICAL_1 = Block.box(0.0D, 0.0D, 2.0D, 2.0D, 2.0D, 14.0D);
    private static final VoxelShape SIDE_VERTICAL_2 = Block.box(0.0D, 14.0D, 2.0D, 2.0D, 16.0D, 14.0D);
    private static final VoxelShape SIDE_VERTICAL_3 = Block.box(14.0D, 0.0D, 2.0D, 16.0D, 2.0D, 14.0D);
    private static final VoxelShape SIDE_VERTICAL_4 = Block.box(14.0D, 14.0D, 2.0D, 16.0D, 16.0D, 14.0D);
    public static final VoxelShape FINAL_VERTICAL_SHAPE = Shapes.or(TOP_VERTICAL_SHAPE, INSIDE_VERTICAL_SHAPE, BOTTOM_VERTICAL_SHAPE, SIDE_VERTICAL_1, SIDE_VERTICAL_2, SIDE_VERTICAL_3, SIDE_VERTICAL_4);

    private static final VoxelShape TOP_TURNED_SHAPE = Block.box(14.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape BOTTOM_TURNED_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 2.0D, 16.0D, 16.0D);
    private static final VoxelShape SIDE_TURNED_1 = Block.box(2.0D, 0.0D, 0.0D, 14.0D, 2.0D, 2.0D);
    private static final VoxelShape SIDE_TURNED_2 = Block.box(2.0D, 14.0D, 0.0D, 14.0D, 16.0D, 2.0D);
    private static final VoxelShape SIDE_TURNED_3 = Block.box(2.0D, 0.0D, 14.0D, 14.0D, 2.0D, 16.0D);
    private static final VoxelShape SIDE_TURNED_4 = Block.box(2.0D, 14.0D, 14.0D, 14.0D, 16.0D, 16.0D);
    /** {@link #FINAL_VERTICAL_SHAPE} for a floor or ceiling crate read from the east or west. */
    public static final VoxelShape FINAL_TURNED_SHAPE = Shapes.or(TOP_TURNED_SHAPE, INSIDE_VERTICAL_SHAPE, BOTTOM_TURNED_SHAPE, SIDE_TURNED_1, SIDE_TURNED_2, SIDE_TURNED_3, SIDE_TURNED_4);

    public CrateBlock(Wood type, CrateLayout layout, Block.Properties props) {
        super(props.lightLevel(x -> 1));

        this.type = type;
        this.layout = layout;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ROTATION, Direction.NORTH).setValue(WATERLOGGED, false));
    }

    public CrateLayout getLayout() {
        return layout;
    }

    public Wood getWoodType() {
        return type;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(FACING).getAxis().isHorizontal()) {
            return FINAL_SHAPE;
        }

        return state.getValue(ROTATION).getAxis() == Direction.Axis.X ? FINAL_TURNED_SHAPE : FINAL_VERTICAL_SHAPE;
    }

    /** The way up the crate's face runs in the world, the way its slots are drawn. */
    public static Direction faceUp(BlockState state) {
        return switch (state.getValue(FACING)) {
            case UP -> state.getValue(ROTATION);
            case DOWN -> state.getValue(ROTATION).getOpposite();
            default -> Direction.UP;
        };
    }

    /** The way the crate's face runs to the right of someone reading it. */
    public static Direction faceRight(BlockState state) {
        Direction facing = state.getValue(FACING);
        return facing.getAxis().isHorizontal() ? facing.getCounterClockWise() : state.getValue(ROTATION).getClockWise();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROTATION, WATERLOGGED);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }

        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluidstate = context.getLevel().getFluidState(context.getClickedPos());

        Direction facing = context.getNearestLookingDirection().getOpposite();
        // A floor or ceiling crate reads the right way up for whoever placed it
        Direction rotation = facing.getAxis().isHorizontal() ? Direction.NORTH : context.getHorizontalDirection();

        return this.defaultBlockState().setValue(FACING, facing).setValue(ROTATION, rotation).setValue(WATERLOGGED, fluidstate.getType() == Fluids.WATER);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter worldIn, BlockPos pos) {
        BlockEntity te = worldIn.getBlockEntity(pos);

        if (te instanceof ILockable) {
            ILockable tileentity = (ILockable) te;

            if (tileentity.isLocked() && !StorageAccessUtil.canAccess(worldIn, pos, player))
                return -1.0F;
        }

        float progress = super.getDestroyProgress(state, player, worldIn, pos);
        // Never an instant break from the front, or the click that takes items out mines a crate that still holds some
        if (progress > MAX_FILLED_DESTROY_PROGRESS && te instanceof CrateBlockEntity crate && !crate.getItemStackStorageHandler().areSlotsEmpty()) {
            BlockHitResult hit = getPlayerPOVHitResult(player.level(), player);
            if (hit.getBlockPos().equals(pos) && hit.getDirection() == state.getValue(FACING)) {
                return MAX_FILLED_DESTROY_PROGRESS;
            }
        }

        return progress;
    }

    @Override
    public void setPlacedBy(Level worldIn, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        BlockEntity tileentity = worldIn.getBlockEntity(pos);

        if (tileentity instanceof INamed) {
            if (stack.has(DataComponents.CUSTOM_NAME)) {
                ((INamed) tileentity).setCustomName(stack.getHoverName());
            }
        }

        ILockable lockeable = (ILockable) worldIn.getBlockEntity(pos);
        if (lockeable != null) {
            lockeable.setLockCode(StorageUtil.getCode(stack));
        }
    }

    /**
     * Drops the contents and upgrades through the block entity while it still exists, but only when
     * the block itself changes: a state change (facing, waterlogging) keeps the block entity.
     */
    @Override
    protected void onRemove(BlockState state, Level worldIn, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (worldIn.getBlockEntity(pos) instanceof CrateBlockEntity crate) {
                crate.onBlockRemoved(worldIn, pos);
            }
            worldIn.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, worldIn, pos, newState, movedByPiston);
    }

    // Copied from Item
    protected BlockHitResult getPlayerPOVHitResult(Level level, Player player) {
        float f = player.getXRot();
        float f1 = player.getYRot();
        Vec3 vec3 = player.getEyePosition();
        float f2 = Mth.cos(-f1 * ((float) Math.PI / 180F) - (float) Math.PI);
        float f3 = Mth.sin(-f1 * ((float) Math.PI / 180F) - (float) Math.PI);
        float f4 = -Mth.cos(-f * ((float) Math.PI / 180F));
        float f5 = Mth.sin(-f * ((float) Math.PI / 180F));
        float f6 = f3 * f4;
        float f7 = f2 * f4;
        double d0 = Services.PLATFORM.getPlayerReachDistance(player);
        Vec3 vec31 = vec3.add((double) f6 * d0, (double) f5 * d0, (double) f7 * d0);
        return level.clip(new ClipContext(vec3, vec31, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
    }

    /**
     * A creative left click on a crate with something in it takes one item out instead of breaking
     * it, as {@link #attack} does in survival - which creative never reaches, its break being instant.
     */
    @Override
    public boolean canPlayerBreak(BlockState state, Level level, BlockPos pos, Player player) {
        if (player.isCreative() && level.getBlockEntity(pos) instanceof CrateBlockEntity crate && !crate.getItemStackStorageHandler().isEmpty() && StorageAccessUtil.canAccess(level, pos, player)) {
            return !crate.attack(player, getPlayerPOVHitResult(level, player));
        }

        return true;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (StorageAccessUtil.canAccess(level, pos, player)) {
            BlockHitResult result = getPlayerPOVHitResult(level, player);
            BlockEntity tileentity = level.getBlockEntity(pos);
            if (tileentity instanceof CrateBlockEntity crate) {
                crate.attack(player, result);
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack heldStack, BlockState state, Level worldIn, BlockPos pos, Player player, InteractionHand handIn, BlockHitResult hit) {
        if (StorageAccessUtil.canAccess(worldIn, pos, player)) {
            if (!player.isShiftKeyDown()) {
                BlockEntity tileentity = worldIn.getBlockEntity(pos);
                if (tileentity instanceof CrateBlockEntity crate) {
                    return crate.use(player, handIn, hit);
                }
            }

            if (!worldIn.isClientSide()) {
                MenuProvider inamedcontainerprovider = this.getMenuProvider(state, worldIn, pos);
                if (inamedcontainerprovider != null) {
                    Services.PLATFORM.openMenu((ServerPlayer) player, inamedcontainerprovider);
                    PiglinAi.angerNearbyPiglins(player, true);
                }
            }
        }

        return ItemInteractionResult.SUCCESS;
    }

    @Override
    @Nullable
    protected MenuProvider getMenuProvider(BlockState state, Level world, BlockPos pos) {
        BlockEntity tileentity = world.getBlockEntity(pos);
        return tileentity instanceof MenuProvider ? (MenuProvider) tileentity : null;
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level worldIn, BlockPos pos, int id, int param) {
        super.triggerEvent(state, worldIn, pos, id, param);
        BlockEntity tileentity = worldIn.getBlockEntity(pos);
        return tileentity == null ? false : tileentity.triggerEvent(id, param);
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter getter, BlockPos pos, Direction dir) {
        if (getter.getBlockEntity(pos) instanceof CrateBlockEntity crate) {
            return crate.getItemStackStorageHandler().getSignalStrength();
        }

        return 0;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState blockState, Level worldIn, BlockPos pos) {
        if (worldIn.getBlockEntity(pos) instanceof CrateBlockEntity crate) {
            return crate.getItemStackStorageHandler().getSignalStrength();
        }

        return 0;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        DirectionProperty turned = state.getValue(FACING).getAxis().isHorizontal() ? FACING : ROTATION;
        return state.setValue(turned, rot.rotate(state.getValue(turned)));
    }

    @SuppressWarnings("deprecation") // NeoForge deprecates BlockState#rotate(Rotation) for its level aware overload; vanilla's own mirror calls this one
    @Override
    protected BlockState mirror(BlockState state, Mirror mirrorIn) {
        DirectionProperty turned = state.getValue(FACING).getAxis().isHorizontal() ? FACING : ROTATION;
        return state.rotate(mirrorIn.getRotation(state.getValue(turned)));
    }

    protected boolean canBeLocked(Level worldIn, BlockPos pos) {
        return !((ILockable) worldIn.getBlockEntity(pos)).isLocked();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrateBlockEntity(pos, state);
    }

    @Override
    public int numSlots(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CrateBlockEntity crate) {
            return crate.getItemStackStorageHandler().getSlots();
        }

        return ICrateSystem.super.numSlots(level, pos);
    }
}
