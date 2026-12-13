package dev.moono.unloadedactivity.datapack;

import com.google.gson.JsonParser;
import dev.moono.unloadedactivity.GameUtils;
import dev.moono.unloadedactivity.UnloadedActivity;
import net.minecraft.resources.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class JsonResourcesCollector extends SimplePreparableReloadListener<Map<#if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif, List<JsonObject>>> {
    #if MC_VER >= MC_1_21_4
    private final FileToIdConverter lister;

    protected JsonResourcesCollector(final FileToIdConverter lister) {
        this.lister = lister;
    }
    #else
    private final String directory;

    protected JsonResourcesCollector(final String directory) {
        this.directory = directory;
    }
    #endif

    protected Map<#if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif, List<JsonObject>> prepare(final ResourceManager manager, final ProfilerFiller profiler) {
        Map<#if MC_VER >= MC_1_21_11 Identifier #else ResourceLocation #endif, List<JsonObject>> result = new HashMap<>();

        #if MC_VER >= MC_1_21_4
        var entries = lister.listMatchingResourceStacks(manager).entrySet();
        #else
        var entries = manager.listResourceStacks(this.directory, location -> location.getPath().endsWith(".json")).entrySet();
        int pathPrefixLength = this.directory.length() + 1;
        int pathSuffixLength = ".json".length();
        #endif

        for(var entry : entries) {
            var location = entry.getKey();
            #if MC_VER >= MC_1_21_4
            var id = lister.fileToId(location);
            #else
            String path = location.getPath();
            var id = GameUtils.parseId(location.getNamespace() + ":" + path.substring(pathPrefixLength, path.length() - pathSuffixLength));
            #endif

            for (var resource : entry.getValue()) {
                try (Reader reader = resource.openAsReader()) {
                    JsonElement parsed = JsonParser.parseReader(reader);
                    if (parsed.isJsonObject()) {
                        result.computeIfAbsent(id, ignored -> new ArrayList<>()).add(parsed.getAsJsonObject());
                        continue;
                    }
                    if (parsed.isJsonArray()) {
                        for (var element : parsed.getAsJsonArray()) {
                            if (!element.isJsonObject()) {
                                UnloadedActivity.LOGGER.error("Data file '{}' from '{}' is a JsonArray, but one of its elements is not a JsonObject. That element will be ignored.", id, location);
                                continue;
                            }
                            result.computeIfAbsent(id, ignored -> new ArrayList<>()).add(element.getAsJsonObject());
                        }
                        continue;
                    }

                    UnloadedActivity.LOGGER.error("Data file '{}' from '{}' didn't return a JsonObject or a JsonArray. It will be ignored.", id, location);
                } catch (Exception e) {
                    UnloadedActivity.LOGGER.error("Couldn't parse data file '{}' from '{}'", id, location, e);
                }
            }
        }

        return result;
    }
}
