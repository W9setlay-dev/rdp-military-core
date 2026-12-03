package com.rdp.militarycore.command;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.DimensionType;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;

/** Captures the live registry used by this world for campaign adapter authoring. */
public final class CampaignRegistryCommand extends CommandBase {
    @Override
    public String getName() {
        return "rdpcampaignregistry";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/rdpcampaignregistry";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 4;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 0) {
            throw new WrongUsageException(getUsage(sender));
        }
        JsonObject report = new JsonObject();
        JsonObject mods = new JsonObject();
        Loader.instance().getActiveModList().stream().sorted(Comparator.comparing(ModContainer::getModId))
                .forEach(mod -> mods.addProperty(mod.getModId(), mod.getVersion()));
        report.add("mods", mods);

        JsonObject entities = new JsonObject();
        ForgeRegistries.ENTITIES.getKeys().stream().sorted().forEach(key ->
                entities.addProperty(key.toString(),
                        Objects.requireNonNull(ForgeRegistries.ENTITIES.getValue(key))
                        .getEntityClass().getName()));
        report.add("entities", entities);

        JsonArray items = new JsonArray();
        ForgeRegistries.ITEMS.getKeys().stream().sorted().forEach(key -> items.add(key.toString()));
        report.add("items", items);

        JsonObject dimensions = new JsonObject();
        Arrays.stream(DimensionManager.getStaticDimensionIDs()).sorted().forEach(id -> {
            DimensionType type = DimensionManager.getProviderType(id);
            dimensions.addProperty(id.toString(), type.getName());
        });
        report.add("dimensions", dimensions);

        Path destination = server.getWorld(0).getSaveHandler().getWorldDirectory().toPath()
                .resolve("rdp-campaign-registry.json");
        try (Writer output = Files.newBufferedWriter(destination, StandardCharsets.UTF_8)) {
            new GsonBuilder().setPrettyPrinting().create().toJson(report, output);
        } catch (IOException exception) {
            throw new CommandException("Could not write campaign registry: %s", exception.getMessage());
        }
        sender.sendMessage(new TextComponentString("Wrote " + destination));
    }
}
