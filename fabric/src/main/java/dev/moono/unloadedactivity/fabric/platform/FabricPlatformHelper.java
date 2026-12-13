package dev.moono.unloadedactivity.fabric.platform;

import dev.moono.unloadedactivity.UnloadedActivityCommand;
import dev.moono.unloadedactivity.platform.IPlatformHelper;

#if MC_VER >= MC_26_4
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
#endif

#if MC_VER >= MC_1_21_1
import dev.moono.unloadedactivity.fabric.mixin.CropBlockInvoker;
#endif

#if MC_VER >= MC_1_19_4
import net.minecraft.core.RegistryAccess;
#endif
import net.minecraft.world.item.crafting.*;
#if MC_VER >= MC_1_21_3
#endif


import dev.moono.unloadedactivity.fabric.mixin.AbstractFurnaceBlockEntityInvoker;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.function.Predicate;

public class FabricPlatformHelper implements IPlatformHelper {
    @Override
    public Path getConfigDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    #if MC_VER >= MC_26_4
    @Override
    public Predicate<CommandSourceStack> getCommandPermission() {
        var predicate = PermissionPredicates.custom(x -> {
            CommandSourceStack source = x.get(PermissionContext.COMMAND_SOURCE_STACK);
            if (source == null) return false;
            return UnloadedActivityCommand.isOwner(source);
        }, false);
        // evil casting but it works
        return (Predicate<CommandSourceStack>)(Object)predicate;
    }
    #endif

    #if MC_VER >= MC_1_21_1
    @Override
    public float getGrowthSpeed(BlockState blockState, BlockGetter blockGetter, BlockPos pos) {
        return CropBlockInvoker.invokeGetGrowthSpeed(blockState.getBlock(), blockGetter, pos);
    }
    #endif

    @Override
    public boolean burn(
        #if MC_VER >= MC_26_1_2
            final NonNullList<ItemStack> items,
            final ItemStack inputItemStack,
            final ItemStack result,
        #else
            #if MC_VER >= MC_1_19_4
            RegistryAccess registryAccess,
            #endif
            #if MC_VER >= MC_1_21_3
            @Nullable RecipeHolder<? extends AbstractCookingRecipe>
            #elif MC_VER >= MC_1_20_2
            @Nullable RecipeHolder<?>
            #else
            @Nullable Recipe<?>
            #endif
            recipe,
            #if MC_VER >= MC_1_21_3
            SingleRecipeInput input,
            #endif
            NonNullList<ItemStack> slots,
            int count,
        #endif
        AbstractFurnaceBlockEntity furnace
    ) {
        #if MC_VER >= MC_26_1_2
        AbstractFurnaceBlockEntityInvoker.invokeBurn(
            items,
            inputItemStack,
            result
        );
        return true;
        #else
        return AbstractFurnaceBlockEntityInvoker.invokeBurn(
            #if MC_VER >= MC_1_19_4 registryAccess, #endif
            recipe,
            #if MC_VER >= MC_1_21_3 input, #endif
            slots,
            count
        );
        #endif
    }
}
