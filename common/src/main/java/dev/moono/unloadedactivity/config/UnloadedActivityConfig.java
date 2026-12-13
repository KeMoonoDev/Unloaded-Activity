package dev.moono.unloadedactivity.config;

#if MC_VER >= MC_26_4
import net.minecraft.commands.arguments.*;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
#elif MC_VER >= MC_1_19_4
import net.minecraft.core.registries.Registries;
import net.minecraft.commands.arguments.ResourceOrTagKeyArgument;
import net.minecraft.commands.arguments.ResourceArgument;
#else
import net.minecraft.commands.arguments.EntitySummonArgument;
import net.minecraft.commands.arguments.StringRepresentableArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.Registry;
import net.minecraft.commands.arguments.ResourceOrTagLocationArgument;
#endif

import dev.moono.unloadedactivity.GameUtils;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.datafixers.util.Either;
import dev.moono.unloadedactivity.UnloadedActivity;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class UnloadedActivityConfig {

    private transient final Reference2BooleanOpenHashMap<Block> blacklistCache = new Reference2BooleanOpenHashMap<>();
    private transient final Reference2BooleanOpenHashMap<EntityType<?>> blacklistEntitiesCache = new Reference2BooleanOpenHashMap<>();

    public static class SimpleOption<T> implements ConfigOption {
        public final ArgumentType<T> argumentType;
        public final T defaultValue;
        public final String name;
        public final Function<Void, T> getter;
        public final Consumer<T> setter;
        public final Class<T> tClass;

        public SimpleOption(ArgumentType<T> argumentType, String name, T defaultValue, Function<Void, T> getter, Consumer<T> setter, Class<T> tClass) {
            this.argumentType = argumentType;
            this.name = name;
            this.defaultValue = defaultValue;
            this.getter = getter;
            this.setter = setter;
            this.tClass = tClass;
        }

        int executeConfigGet(CommandContext<CommandSourceStack> context) {
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(this.name + " is currently set to: " + this.getter.apply(null)), false);
            #else
            context.getSource().sendSuccess(Component.literal(this.name + " is currently set to: " + this.getter.apply(null)), false);
            #endif
            return 0;
        }

        int executeConfigSet(CommandContext<CommandSourceStack> context) {
            T value = context.getArgument("value", this.tClass);
            this.setter.accept(value);
            UnloadedActivity.saveConfig();
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(this.name + " has been set to: " + value), true);
            #else
            context.getSource().sendSuccess(Component.literal(this.name + " has been set to: " + value), true);
            #endif
            return 0;
        }

        @Override
        public void addCommand(LiteralArgumentBuilder<CommandSourceStack> argumentBuilder, CommandBuildContext context) {
            argumentBuilder.then(literal(this.name).executes(this::executeConfigGet)
                .then(argument("value", this.argumentType).executes(this::executeConfigSet))
            );
        }
    }

    public record SimulationClockOption (
        String name,
        Supplier<SimulationClock> getter,
        Consumer<SimulationClock> setter
    ) implements ConfigOption {

        int executeConfigGet(CommandContext<CommandSourceStack> context) {
                #if MC_VER >= MC_1_20_1
                context.getSource().sendSuccess(() -> Component.literal(this.name + " is currently set to: " + this.getter.get().name()), false);
                #else
                context.getSource().sendSuccess(Component.literal(this.name + " is currently set to: " + this.getter.get().name()), false);
                #endif
                return 0;
            }

        int executeConfigSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
            String input = context.getArgument("value", String.class);

            for (SimulationClock clock : SimulationClock.values()) {
                if (clock.name().equals(input)) {
                    this.setter.accept(clock);
                    UnloadedActivity.saveConfig();
                    #if MC_VER >= MC_1_20_1
                    context.getSource().sendSuccess(() -> Component.literal(this.name + " has been set to: " + clock.name()), true);
                    #else
                    context.getSource().sendSuccess(Component.literal(this.name + " has been set to: " + clock.name()), true);
                    #endif
                    return 0;
                }
            }

            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().create();
        }

        @Override
        public void addCommand(LiteralArgumentBuilder<CommandSourceStack> argumentBuilder, CommandBuildContext context) {
            #if MC_VER >= MC_26_4
            var stringListSuggestions = SuggestionProviders.serverOnly(
                (server, ctx, builder) -> {
                    String input = builder.getRemainingLowerCase();
                    for (SimulationClock clock : SimulationClock.values()) {
                        if (clock.name().toLowerCase().startsWith(input))
                            builder.suggest(clock.name());
                    }
                    return builder.buildFuture();
                }
            );
            #else
            var stringListSuggestions = new SuggestionProvider<CommandSourceStack>() {
                @Override
                public CompletableFuture<Suggestions> getSuggestions(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) throws CommandSyntaxException {
                    String input = builder.getRemainingLowerCase();
                    for (SimulationClock clock : SimulationClock.values()) {
                        if (clock.name().toLowerCase().startsWith(input))
                            builder.suggest(clock.name());
                    }
                    return builder.buildFuture();
                }
            };
            #endif

            #if MC_VER >= MC_26_4
            var argumentType = StringArgument.word();
            #else
            StringArgumentType argumentType = StringArgumentType.word();
            #endif

            argumentBuilder.then(literal(this.name).executes(this::executeConfigGet)
                .then(
                    argument("value", argumentType)
                        .suggests(stringListSuggestions)
                        .executes(this::executeConfigSet)
                )
            );
        }
    }

    public static class EntityList implements ConfigOption {
        public final String name;
        public final Supplier<List<#if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif>> getter;

        public EntityList(String name, Supplier<List<#if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif>> getter) {
            this.name = name;
            this.getter = getter;
        }

        int executeConfigGet(CommandContext<CommandSourceStack> context) {
            var list = this.getter.get();
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(this.name + " has the following values: " + list.toString()), false);
            #else
            context.getSource().sendSuccess(Component.literal(this.name + " has the following values: " + list.toString()), false);
            #endif
            return 0;
        }

        int executeConfigAdd(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
            #if MC_VER >= MC_1_19_4
            Holder.Reference<EntityType<?>> entityType = ResourceArgument.getResource(context, "value", Registries.ENTITY_TYPE);
            #if MC_VER >= MC_1_21_11
            var entityId = entityType.key().identifier();
            #else
            var entityId = entityType.key().location();
            #endif
            #else
            var entityId = EntitySummonArgument.getSummonableEntity(context, "value");
            #endif

            var list = this.getter.get();

            if (list.contains(entityId)) {
                #if MC_VER >= MC_1_20_1
                context.getSource().sendSuccess(() -> Component.literal(this.name + " already has the value " + entityId), true);
                #else
                context.getSource().sendSuccess(Component.literal(this.name + " already has the value " + entityId), true);
                #endif
                return 0;
            }
            list.add(entityId);
            UnloadedActivity.config.blacklistCache.clear();
            UnloadedActivity.saveConfig();
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(entityId + " has been added to " + this.name), true);
            #else
            context.getSource().sendSuccess(Component.literal(entityId + " has been added to " + this.name), true);
            #endif
            return 0;
        }

        int executeConfigRemove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
            String input = context.getArgument("value", String.class);

            String finalValue = #if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif.read(new StringReader(input)).toString();

            var list = this.getter.get();

            boolean removed = list.removeIf(entityId -> entityId.toString().equals(finalValue));

            if (!removed) {
                #if MC_VER >= MC_1_20_1
                context.getSource().sendSuccess(() -> Component.literal(this.name + " doesn't have the value " + finalValue), true);
                #else
                context.getSource().sendSuccess(Component.literal(this.name + " doesn't have the value " + finalValue), true);
                #endif
                return 0;
            }

            UnloadedActivity.config.blacklistEntitiesCache.clear();
            UnloadedActivity.saveConfig();
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(finalValue + " has been removed from " + this.name), true);
            #else
            context.getSource().sendSuccess(Component.literal(finalValue + " has been removed from " + this.name), true);
            #endif
            return 0;
        }

        @Override
        public void addCommand(LiteralArgumentBuilder<CommandSourceStack> argumentBuilder, CommandBuildContext context) {
            var listGetter = this.getter;
            #if MC_VER >= MC_26_4
            var stringListSuggestions = SuggestionProviders.serverOnly(
                    (server, ctx, builder) -> {
                        var list = listGetter.get();
                        String input = builder.getRemainingLowerCase();
                        for (var option : list) {
                            String optionString = option.toString();
                            if (optionString.contains(input)) {
                                builder.suggest(option.toString());
                            }
                        }
                        return builder.buildFuture();
                    }
            );
            #else
            var stringListSuggestions = new SuggestionProvider<CommandSourceStack>() {
                @Override
                public CompletableFuture<Suggestions> getSuggestions(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) throws CommandSyntaxException {
                    var list = listGetter.get();
                    String input = builder.getRemainingLowerCase();
                    for (var option : list) {
                        String optionString = option.toString();
                        if (optionString.contains(input)) {
                            builder.suggest(option.toString());
                        }
                    }
                    return builder.buildFuture();
                }
            };
            #endif

            #if MC_VER >= MC_26_4
            ArgumentType<Holder.Reference<?>> argumentType = ResourceArgument.resource(Registries.ENTITY_TYPE);
            #elif MC_VER >= MC_1_19_4
            ResourceArgument<EntityType<?>> argumentType = new ResourceArgument<>(context, Registries.ENTITY_TYPE);
            #else
            EntitySummonArgument argumentType = new EntitySummonArgument();
            #endif

            #if MC_VER >= MC_26_4
            var removeArgumentType = StringArgument.greedyString();
            #else
            StringArgumentType removeArgumentType = StringArgumentType.greedyString();
            #endif

            argumentBuilder.then(literal(this.name)
                .then(literal("list").executes(this::executeConfigGet))
                .then(literal("add").then(argument("value", argumentType)
                    #if MC_VER < MC_1_19_4 .suggests(SuggestionProviders.SUMMONABLE_ENTITIES) #endif
                    .executes(this::executeConfigAdd)
                ))
                .then(literal("remove").then(argument("value", removeArgumentType).suggests(stringListSuggestions).executes(this::executeConfigRemove)))
            );
        }
    }

    public static class BlockOrTagList implements ConfigOption {
        public final String name;
        public final Supplier<List<BlockOrTag>> getter;

        public BlockOrTagList(String name, Supplier<List<BlockOrTag>> getter) {
            this.name = name;
            this.getter = getter;
        }

        int executeConfigGet(CommandContext<CommandSourceStack> context) {
            var list = this.getter.get();
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(this.name + " has the following values: " + list.toString()), false);
            #else
            context.getSource().sendSuccess(Component.literal(this.name + " has the following values: " + list.toString()), false);
            #endif
            return 0;
        }

        int executeConfigAdd(CommandContext<CommandSourceStack> context) {
            #if MC_VER >= MC_26_4
            ResourceOrTagArgument.Result<Block> input = context.getArgument("value", ResourceOrTagArgument.Result.class);
            #elif MC_VER >= MC_1_19_4
            ResourceOrTagKeyArgument.Result<Block> input = context.getArgument("value", ResourceOrTagKeyArgument.Result.class);
            #else
            ResourceOrTagLocationArgument.Result<Block> input = context.getArgument("value", ResourceOrTagLocationArgument.Result.class);
            #endif
            #if MC_VER >= MC_26_4
            Either<Holder.Reference<Block>, HolderSet.Named<Block>> eitherBlockOrTag = input.unwrap();
            #else
            Either<ResourceKey<Block>, TagKey<Block>> eitherBlockOrTag = input.unwrap();
            #endif

            BlockOrTag blockOrTag;
            if (eitherBlockOrTag.left().isPresent()) {
                #if MC_VER >= MC_26_4
                blockOrTag = new BlockOrTag(false, eitherBlockOrTag.left().get().key().identifier());
                #elif MC_VER >= MC_1_21_11
                blockOrTag = new BlockOrTag(false, eitherBlockOrTag.left().get().identifier());
                #else
                blockOrTag = new BlockOrTag(false, eitherBlockOrTag.left().get().location());
                #endif
            } else {
                #if MC_VER >= MC_26_4
                blockOrTag = new BlockOrTag(true, eitherBlockOrTag.right().orElseThrow().key().location());
                #else
                blockOrTag = new BlockOrTag(true, eitherBlockOrTag.right().orElseThrow().location());
                #endif
            }

            var list = this.getter.get();

            if (list.contains(blockOrTag)) {
                #if MC_VER >= MC_1_20_1
                context.getSource().sendSuccess(() -> Component.literal(this.name + " already has the value " + blockOrTag), true);
                #else
                context.getSource().sendSuccess(Component.literal(this.name + " already has the value " + blockOrTag), true);
                #endif
                return 0;
            }
            list.add(blockOrTag);
            UnloadedActivity.config.blacklistCache.clear();
            UnloadedActivity.saveConfig();
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(blockOrTag + " has been added to " + this.name), true);
            #else
            context.getSource().sendSuccess(Component.literal(blockOrTag + " has been added to " + this.name), true);
            #endif
            return 0;
        }

        int executeConfigRemove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
            String input = context.getArgument("value", String.class);

            String finalValue;

            // If user just writes "stone", this will correct it to "minecraft:stone"
            if (input.startsWith("#")) {
                finalValue = "#" + #if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif.read(new StringReader(input.substring(1)));
            } else {
                finalValue = #if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif.read(new StringReader(input)).toString();
            }

            var list = this.getter.get();

            boolean removed = list.removeIf(blockOrTag -> blockOrTag.toString().equals(finalValue));

            if (!removed) {
                #if MC_VER >= MC_1_20_1
                context.getSource().sendSuccess(() -> Component.literal(this.name + " doesn't have the value " + finalValue), true);
                #else
                context.getSource().sendSuccess(Component.literal(this.name + " doesn't have the value " + finalValue), true);
                #endif
                return 0;
            }

            UnloadedActivity.config.blacklistCache.clear();
            UnloadedActivity.saveConfig();
            #if MC_VER >= MC_1_20_1
            context.getSource().sendSuccess(() -> Component.literal(finalValue + " has been removed from " + this.name), true);
            #else
            context.getSource().sendSuccess(Component.literal(finalValue + " has been removed from " + this.name), true);
            #endif
            return 0;
        }

        @Override
        public void addCommand(LiteralArgumentBuilder<CommandSourceStack> argumentBuilder, CommandBuildContext context) {
            var listGetter = this.getter;
            #if MC_VER >= MC_26_4
            var stringListSuggestions = SuggestionProviders.serverOnly(
                    (server, ctx, builder) -> {
                        var list = listGetter.get();
                        String input = builder.getRemainingLowerCase();
                        for (var option : list) {
                            String optionString = option.toString();
                            if (optionString.contains(input)) {
                                builder.suggest(option.toString());
                            }
                        }
                        return builder.buildFuture();
                    }
            );
            #else
            var stringListSuggestions = new SuggestionProvider<CommandSourceStack>() {
                @Override
                public CompletableFuture<Suggestions> getSuggestions(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) throws CommandSyntaxException {
                    var list = listGetter.get();
                    String input = builder.getRemainingLowerCase();
                    for (var option : list) {
                        String optionString = option.toString();
                        if (optionString.contains(input)) {
                            builder.suggest(option.toString());
                        }
                    }
                    return builder.buildFuture();
                }
            };
            #endif

            #if MC_VER >= MC_26_4
            ArgumentType<ResourceOrTagArgument.Result<?>> argumentType = ResourceOrTagArgument.resourceOrTag(Registries.BLOCK);
            #elif MC_VER >= MC_1_19_4
            ResourceOrTagKeyArgument<Block> argumentType = new ResourceOrTagKeyArgument<Block>(Registries.BLOCK);
            #else
            ResourceOrTagLocationArgument<Block> argumentType = new ResourceOrTagLocationArgument<Block>(Registry.BLOCK_REGISTRY);
            #endif

            #if MC_VER >= MC_26_4
            var removeArgumentType = StringArgument.greedyString();
            #else
            StringArgumentType removeArgumentType = StringArgumentType.greedyString();
            #endif

            argumentBuilder.then(literal(this.name)
                .then(literal("list").executes(this::executeConfigGet))
                .then(literal("add").then(argument("value", argumentType).executes(this::executeConfigAdd)))
                .then(literal("remove").then(argument("value", removeArgumentType).suggests(stringListSuggestions).executes(this::executeConfigRemove)))
            );
        }
    }

    public transient final ArrayList<ConfigOption> configOptions = new ArrayList<>();

    public void registerInt(String name, int defaultValue, int minValue, int maxValue, Function<Void, Integer> getter, Consumer<Integer> setter) {
        #if MC_VER >= MC_26_4
        var argumentType = IntegerArgument.integer(minValue, maxValue);
        #else
        IntegerArgumentType argumentType = IntegerArgumentType.integer(minValue, maxValue);
        #endif
        SimpleOption<Integer> configOption = new SimpleOption<>(argumentType, name, defaultValue, getter, setter, int.class);
        configOptions.add(configOption);
    }

    public void registerFloat(String name, float defaultValue, float minValue, float maxValue, Function<Void, Float> getter, Consumer<Float> setter) {
        #if MC_VER >= MC_26_4
        var argumentType = FloatArgument.floatArg(minValue, maxValue);
        #else
        FloatArgumentType argumentType = FloatArgumentType.floatArg(minValue, maxValue);
        #endif
        SimpleOption<Float> configOption = new SimpleOption<>(argumentType, name, defaultValue, getter, setter, float.class);
        configOptions.add(configOption);
    }

    public void registerBoolean(String name, boolean defaultValue, Function<Void, Boolean> getter, Consumer<Boolean> setter) {
        #if MC_VER >= MC_26_4
        var argumentType = BooleanArgument.bool();
        #else
        BoolArgumentType argumentType = BoolArgumentType.bool();
        #endif
        SimpleOption<Boolean> configOption = new SimpleOption<>(argumentType, name, defaultValue, getter, setter, boolean.class);
        configOptions.add(configOption);
    }

    public void registerSimulationClock(String name, Supplier<SimulationClock> getter, Consumer<SimulationClock> setter) {
        configOptions.add(new SimulationClockOption(name, getter, setter));
    }

    public void registerEntityList(String name, Supplier<List<#if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif>> getter) {
        configOptions.add(new EntityList(name, getter));
    }

    public void registerBlockOrTagList(String name, Supplier<List<BlockOrTag>> getter) {
        configOptions.add(new BlockOrTagList(name, getter));
    }

    public boolean isBlockBlacklisted(Block block) {
        boolean blacklistHasBlocks = !blacklistedBlocks.isEmpty();
        return blacklistHasBlocks && blacklistCache.computeIfAbsent(block, (unused) -> {
            var blockId = GameUtils.getBlockId(block);
            for (var blacklisted : blacklistedBlocks) {
                boolean isBlacklisted;
                if (blacklisted.isTag) {
                    isBlacklisted = GameUtils.getBlockTags(block)
                            .anyMatch(tagKey -> tagKey.location().equals(blacklisted.id));
                } else {
                    isBlacklisted = blockId.equals(blacklisted.id);
                }

                if (isBlacklisted) return true;
            }
            return false;
        });
    }

    public boolean isEntityBlacklisted(Entity entity) {
        boolean blacklistHasEntities = !blacklistedEntities.isEmpty();
        return blacklistHasEntities && blacklistEntitiesCache.computeIfAbsent(entity.getType(), (entityType) -> {
            var entityId = EntityType.getKey(entityType);
            for (var blacklistedEntityId : blacklistedEntities) {
                boolean isBlacklisted = entityId.equals(blacklistedEntityId);
                if (isBlacklisted) return true;
            }
            return false;
        });
    }

    public UnloadedActivityConfig() {
        #if MC_VER >= MC_26_1_2
        registerBoolean(
                "fallbackToOverworldTime", fallbackToOverworldTime,
                unused -> fallbackToOverworldTime,
                val -> fallbackToOverworldTime = val
        );
        #endif

        registerSimulationClock(
            "simulationClock",
            () -> simulationClock,
            val -> simulationClock = val
        );

        registerFloat(
                "unloadedSimulationSpeed", unloadedSimulationSpeed, 0, 1,
                unused -> unloadedSimulationSpeed,
                val -> unloadedSimulationSpeed = val
        );

        registerInt(
                "tickDifferenceThreshold", tickDifferenceThreshold, 1, Integer.MAX_VALUE,
                unused -> tickDifferenceThreshold,
                val -> tickDifferenceThreshold = val
        );

        registerInt(
                "maxNegativeBinomialAttempts", maxNegativeBinomialAttempts, 1, Integer.MAX_VALUE,
                unused -> maxNegativeBinomialAttempts,
                val -> maxNegativeBinomialAttempts = val
        );

        registerInt(
                "groupTickDifferenceThreshold", groupTickDifferenceThreshold, 1, Integer.MAX_VALUE,
                unused -> groupTickDifferenceThreshold,
                val -> groupTickDifferenceThreshold = val
        );

        registerFloat(
                "maxGroupTickDeviationScale", maxGroupTickDeviationScale, 0F, 1F,
                unused -> maxGroupTickDeviationScale,
                val -> maxGroupTickDeviationScale = val
        );

        registerInt(
                "maxForcedChunkLoads", maxForcedChunkLoads, 0, Integer.MAX_VALUE,
                unused -> maxForcedChunkLoads,
                val -> maxForcedChunkLoads = val
        );

        registerInt(
                "maxGroupUpdatesPerTick", maxGroupUpdatesPerTick, 0, Integer.MAX_VALUE,
                unused -> maxGroupUpdatesPerTick,
                val -> maxGroupUpdatesPerTick = val
        );

        registerInt(
                "maxGroupTickIterations", maxGroupTickIterations, 1, Integer.MAX_VALUE,
                unused -> maxGroupTickIterations,
                val -> maxGroupTickIterations = val
        );

        registerInt(
                "minGroupTickIterations", minGroupTickIterations, 1, Integer.MAX_VALUE,
                unused -> minGroupTickIterations,
                val -> minGroupTickIterations = val
        );

        registerFloat(
                "groupTickUpdateStrength", groupTickUpdateStrength, 0F, 100F,
                unused -> groupTickUpdateStrength,
                val -> groupTickUpdateStrength = val
        );

        registerInt(
                "maxGroupTickSize", maxGroupTickSize, 1, Integer.MAX_VALUE,
                unused -> maxGroupTickSize,
                val -> maxGroupTickSize = val
        );

        registerBoolean(
                "debugLogs", debugLogs,
                unused -> debugLogs,
                val -> debugLogs = val
        );

        registerBoolean(
                "convertCCAData", convertCCAData,
                unused -> convertCCAData,
                val -> convertCCAData = val
        );

        registerInt(
                "maxChunksIndexedPerTick", maxChunksIndexedPerTick, 1, 32767,
                unused -> maxChunksIndexedPerTick,
                val -> maxChunksIndexedPerTick = val
        );

        registerInt(
                "maxChunkUpdatesPerTick", maxChunkUpdatesPerTick, 1, 32767,
                unused -> maxChunkUpdatesPerTick,
                val -> maxChunkUpdatesPerTick = val
        );

        registerBoolean(
                "randomizeBlockUpdates", randomizeBlockUpdates,
                unused -> randomizeBlockUpdates,
                val -> randomizeBlockUpdates = val
        );

        registerBlockOrTagList("blacklistedBlocks", () -> blacklistedBlocks);
        registerEntityList("blacklistedEntities", () -> blacklistedEntities);

        registerBoolean(
                "multiplyMaxChunkUpdatesPerPlayer", multiplyMaxChunkUpdatesPerPlayer,
                unused -> multiplyMaxChunkUpdatesPerPlayer,
                val -> multiplyMaxChunkUpdatesPerPlayer = val
        );

        registerBoolean(
                "multiplyMaxChunksIndexedPerPlayer", multiplyMaxChunksIndexedPerPlayer,
                unused -> multiplyMaxChunksIndexedPerPlayer,
                val -> multiplyMaxChunksIndexedPerPlayer = val
        );

        registerBoolean(
                "enableSimulatingRandomTicks", enableSimulatingRandomTicks,
                unused -> enableSimulatingRandomTicks,
                val -> enableSimulatingRandomTicks = val
        );

        registerBoolean(
                "enableSimulatingPrecipitationTicks", enableSimulatingPrecipitationTicks,
                unused -> enableSimulatingPrecipitationTicks,
                val -> enableSimulatingPrecipitationTicks = val
        );

                registerBoolean(
                "enableSimulatingGroups", enableSimulatingGroups,
                unused -> enableSimulatingGroups,
                val -> enableSimulatingGroups = val
        );

        registerBoolean(
                "enableSimulatingBlockEntities", enableSimulatingBlockEntities,
                unused -> enableSimulatingBlockEntities,
                val -> enableSimulatingBlockEntities = val
        );

        registerBoolean(
                "enableSimulatingEntities", enableSimulatingEntities,
                unused -> enableSimulatingEntities,
                val -> enableSimulatingEntities = val
        );
    }


    //General
    #if MC_VER >= MC_26_1_2
    public boolean fallbackToOverworldTime = true;
    #endif
    public SimulationClock simulationClock = SimulationClock.DAY_TIME;
    public float unloadedSimulationSpeed = 1.0f;
    public int tickDifferenceThreshold = 100;
    public int maxNegativeBinomialAttempts = 20;
    public boolean debugLogs = false;
    public boolean convertCCAData = true;

    //Group
    public int maxGroupUpdatesPerTick = 1;
    public int groupTickDifferenceThreshold = 1000;
    public float maxGroupTickDeviationScale = 0.1F;
    public int maxForcedChunkLoads = 0;
    public int maxGroupTickIterations = 128;
    public int minGroupTickIterations = 8;
    public float groupTickUpdateStrength = 1F;
    public int maxGroupTickSize = 2500;

    //Chunk
    public int maxChunksIndexedPerTick = 4;
    public int maxChunkUpdatesPerTick = 24;
    public boolean randomizeBlockUpdates = false;
    public final ArrayList<BlockOrTag> blacklistedBlocks = new ArrayList<>();
    public final ArrayList<#if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif> blacklistedEntities = new ArrayList<>();
    public boolean multiplyMaxChunkUpdatesPerPlayer = false;
    public boolean multiplyMaxChunksIndexedPerPlayer = false;

    //Enable
    public boolean enableSimulatingRandomTicks = true;
    public boolean enableSimulatingPrecipitationTicks = true;
    public boolean enableSimulatingGroups = true;
    public boolean enableSimulatingBlockEntities = true;
    public boolean enableSimulatingEntities = true;
}
