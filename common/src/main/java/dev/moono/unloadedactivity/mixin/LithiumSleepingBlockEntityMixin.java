package dev.moono.unloadedactivity.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.moono.unloadedactivity.GameUtils;
import dev.moono.unloadedactivity.UnloadedActivity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

@Pseudo
@Mixin(
    targets = {
        "net/caffeinemc/mods/lithium/common/block/entity/SleepingBlockEntity",
        "me/jellysquid/mods/lithium/common/block/entity/SleepingBlockEntity"
    },
    remap = false
)
public interface LithiumSleepingBlockEntityMixin {
    @Inject(
            method = "wakeUpNow",
            locals = LocalCapture.CAPTURE_FAILHARD,
            require = 0,
            at = @At("RETURN")
    )
    default void unloadedactivity$wakeUpNow(CallbackInfo ci, TickingBlockEntity sleepingTicker) {
        updateBlockEntityTimes(sleepingTicker);
    }

    @Inject(
            method = "lithium$stopSleeping",
            require = 0,
            at = @At("RETURN")
    )
    default void unloadedactivity$stopSleeping(CallbackInfo ci) throws InvocationTargetException, IllegalAccessException {
        Class<?> thisClass = this.getClass();

        // Instead of importing the mod to get access to the proper class types, I get the methods at runtime.
        // This is so that I don't have to import the mod and so that it older mc versions will still work
        // if Lithium devs decide to backport the refactored block entity sleeping.
        // Hopefully there won't be any more refactors.
        Method getTicker;
        try {
            getTicker = thisClass.getMethod("lithium$getTickWrapper");
        } catch (NoSuchMethodException e) {
            throw new RuntimeException("Couldn't find \"lithium$getTickWrapper\" method for " + thisClass + ". Please report this to the Unloaded Activity developer.\n" + e);
        }

        TickingBlockEntity ticker = (TickingBlockEntity)getTicker.invoke(this);
        updateBlockEntityTimes(ticker);
    }

    @Unique
    private static void updateBlockEntityTimes(TickingBlockEntity ticker) {
        if (ticker == null) return;

        if (ticker instanceof RebindableTickingBlockEntityWrapperAccessor wrappedTicker) {
            ticker = wrappedTicker.unloadedactivity$getTicker();
        }

        // Surely there won't be a wrapper inside a wrapper right?
        if (ticker instanceof BoundTickingBlockEntityAccessor accessor) {
            BlockEntity blockEntity = accessor.unloadedactivity$getBlockEntity();
            Level level = blockEntity.getLevel();
            if (level instanceof ServerLevel serverLevel) {
                long currentDayTick = GameUtils.getDayTime(serverLevel);
                long currentGameTick = serverLevel.getGameTime();
                long currentMs = System.currentTimeMillis();
                blockEntity.setLastDayTick(currentDayTick);
                blockEntity.setLastGameTick(currentGameTick);
                blockEntity.setLastMs(currentMs);
            }
        }
    }

    @Inject(
            method = {"wakeUpNow", "lithium$stopSleeping"},
            at = @At("RETURN")
    )
    default void unloadedactivity$failingInject(CallbackInfo ci) {
        // This is an inject which is meant to fail if Lithium decided to refactor their sleeping block entity system.
        // This is needed because both injects above have "require" set to 0 to allow it to work with both new and old versions of Lithium.
    }
}
