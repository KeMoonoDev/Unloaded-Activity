package dev.moono.unloadedactivity.neoforge.platform;

#if MC_VER >= MC_1_21_1
import dev.moono.unloadedactivity.neoforge.mixin.CropBlockInvoker;
#endif

#if MC_VER >= MC_26_4
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
#endif

#if MC_VER >= MC_1_19_4
import net.minecraft.core.RegistryAccess;
#endif

import net.minecraft.world.item.crafting.*;

import net.minecraft.core.NonNullList;
import dev.moono.unloadedactivity.platform.IPlatformHelper;
import dev.moono.unloadedactivity.neoforge.mixin.AbstractFurnaceBlockEntityInvoker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.function.Predicate;

public class NeoForgePlatformHelper implements IPlatformHelper {
    @Override
    public Path getConfigDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    #if MC_VER >= MC_26_4
    @Override
    public Predicate<CommandSourceStack> getCommandPermission() {
        // NeoForge doesn't currently have any api yet for custom predicates.
        // For now, commands won't be runnable on singleplayer if the user doesn't have op 4.
        return Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS);
    }
    #endif

    #if MC_VER >= MC_1_21_1
    @Override
    public float getGrowthSpeed(BlockState blockState, BlockGetter blockGetter, BlockPos pos) {
        return CropBlockInvoker.invokeGetGrowthSpeed(blockState, blockGetter, pos);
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
        #if MC_VER >= MC_1_20_6
        return AbstractFurnaceBlockEntityInvoker.invokeBurn(
            #if MC_VER >= MC_1_19_4 registryAccess, #endif
            recipe,
            #if MC_VER >= MC_1_21_3 input, #endif
            slots,
            count
            #if MC_VER <= MC_1_21_1 , furnace #endif
        );
        #else
        AbstractFurnaceBlockEntityInvoker furnaceInvoker = (AbstractFurnaceBlockEntityInvoker) furnace;
        return furnaceInvoker.invokeBurn(#if MC_VER >= MC_1_19_4 registryAccess, #endif recipe, slots, count);
        #endif
        #endif
    }
}
