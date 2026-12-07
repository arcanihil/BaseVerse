package com.arcanihil.baseverse.magic;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Connectable wooden Magic Table used to place an Enchanted Book and awaken/train Magical Essence.
 */
public class MagicTableBlock extends BaseEntityBlock {
    public static final MapCodec<MagicTableBlock> CODEC = simpleCodec(MagicTableBlock::new);
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty MAGIC = BooleanProperty.create("magic");

    private static final VoxelShape TOP_CENTER = Block.box(1, 12, 1, 15, 16, 15);
    private static final VoxelShape TOP_NORTH = Block.box(1, 12, 0, 15, 16, 1);
    private static final VoxelShape TOP_SOUTH = Block.box(1, 12, 15, 15, 16, 16);
    private static final VoxelShape TOP_WEST = Block.box(0, 12, 1, 1, 16, 15);
    private static final VoxelShape TOP_EAST = Block.box(15, 12, 1, 16, 16, 15);
    private static final VoxelShape LEG_NW = Block.box(2, 0, 2, 4, 12, 4);
    private static final VoxelShape LEG_NE = Block.box(12, 0, 2, 14, 12, 4);
    private static final VoxelShape LEG_SW = Block.box(2, 0, 12, 4, 12, 14);
    private static final VoxelShape LEG_SE = Block.box(12, 0, 12, 14, 12, 14);

    public MagicTableBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, false)
                .setValue(SOUTH, false)
                .setValue(EAST, false)
                .setValue(WEST, false)
                .setValue(MAGIC, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, MAGIC);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return this.defaultBlockState()
                .setValue(NORTH, canConnect(level.getBlockState(pos.north())))
                .setValue(SOUTH, canConnect(level.getBlockState(pos.south())))
                .setValue(EAST, canConnect(level.getBlockState(pos.east())))
                .setValue(WEST, canConnect(level.getBlockState(pos.west())));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean connected = canConnect(neighborState);
        return switch (direction) {
            case NORTH -> state.setValue(NORTH, connected);
            case SOUTH -> state.setValue(SOUTH, connected);
            case EAST -> state.setValue(EAST, connected);
            case WEST -> state.setValue(WEST, connected);
            default -> super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        };
    }

    private static boolean canConnect(BlockState neighbor) {
        return neighbor.getBlock() instanceof MagicTableBlock;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean n = state.getValue(NORTH);
        boolean s = state.getValue(SOUTH);
        boolean e = state.getValue(EAST);
        boolean w = state.getValue(WEST);
        VoxelShape shape = TOP_CENTER;
        if (n) shape = Shapes.or(shape, TOP_NORTH);
        if (s) shape = Shapes.or(shape, TOP_SOUTH);
        if (e) shape = Shapes.or(shape, TOP_EAST);
        if (w) shape = Shapes.or(shape, TOP_WEST);
        if (!n && !w) shape = Shapes.or(shape, LEG_NW);
        if (!n && !e) shape = Shapes.or(shape, LEG_NE);
        if (!s && !w) shape = Shapes.or(shape, LEG_SW);
        if (!s && !e) shape = Shapes.or(shape, LEG_SE);
        return shape;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MagicTableBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                             Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MagicTableBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (be.getBook().isEmpty() && stack.is(Items.ENCHANTED_BOOK)) {
            if (!level.isClientSide) {
                ItemStack toPlace = player.isCreative() ? stack.copyWithCount(1) : stack.split(1);
                be.setBook(toPlace);
                if (!state.getValue(MAGIC)) {
                    level.setBlock(pos, state.setValue(MAGIC, true), 3);
                }
                level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MagicTableBlockEntity be) || be.getBook().isEmpty()) {
            return InteractionResult.PASS;
        }

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                ItemStack taken = be.takeBook();
                if (!player.getInventory().add(taken)) {
                    player.drop(taken, false);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.0F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!be.getBook().is(Items.ENCHANTED_BOOK)) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            be.concentrate(serverPlayer);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MagicTableBlockEntity be) {
            if (!be.getBook().isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), be.getBook());
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
