package com.equilibrium;

import com.equilibrium.worldgen.classic.ClassicBiomeSource;
import com.equilibrium.worldgen.classic.ClassicChunkGenerator;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import java.util.Optional;

import com.equilibrium.block.CraftingDifficultyHelper;
import com.equilibrium.block.UseBlockActionUtil;
import com.equilibrium.block.anvil.AnvilBlocks;
import com.equilibrium.block.crafting_table.CraftingTableBlocks;
import com.equilibrium.block.enchanting_table.EnchantingTableBlocks;
import com.equilibrium.block.furnace.FurnaceBlocks;
import com.equilibrium.block.furnace.FurnaceEntityRegistry;
import com.equilibrium.block.material.MaterialBlocks;
import com.equilibrium.block.miscellaneous.MiscellaneousBlocks;
import com.equilibrium.block.ore.OreBlocks;
import com.equilibrium.block.reference.BlocksHardnessList;
import com.equilibrium.common_gamerules.GameRuleRegister;
import com.equilibrium.difficulty_entry.DifficultyEntryRegister;
import com.equilibrium.entity.arrow_attach.ArrowDeathHandler;
import com.equilibrium.entity.goal.BreakBlockGoal;
import com.equilibrium.item.armor.ArmorItems;
import com.equilibrium.item.coin.CoinItems;
import com.equilibrium.item.fishrod.FishingRods;
import com.equilibrium.item.food.FoodItems;
import com.equilibrium.item.material.MaterialItems;
import com.equilibrium.item.ModItemGroups;
import com.equilibrium.item.miscellaneous.MiscellaneousItems;
import com.equilibrium.item.tool.ToolItems;
import com.equilibrium.item.vanilla_modify.FoodComponentModifier;
import com.equilibrium.item.vanilla_modify.MaxDamageModifier;
import com.equilibrium.item.vanilla_modify.MaxStackSizeModifier;
import com.equilibrium.network.*;
import com.equilibrium.server_and_client.server.SoundEventRegistry;
import com.equilibrium.server_and_client.server.command.ServerCommands;
import com.equilibrium.server_and_client.server.event.*;
import com.equilibrium.server_and_client.server.event.break_block_strategy.BreakBlockEvent;
import com.equilibrium.server_and_client.server.persistent_state.MapNbtSerializer;
import com.equilibrium.server_and_client.server.persistent_state.StateSaverAndLoader;
import com.equilibrium.status.RegisterStatusEffect;
import com.equilibrium.structure.StructureRegister;
import com.equilibrium.tags.ModBlockTags;
import com.equilibrium.tags.ModEntityTags;
import com.equilibrium.tags.ModItemTags;
import com.equilibrium.util.AdvancementRemover;
import com.equilibrium.util.BooleanStorageUtil;
import com.equilibrium.util.XpHashMap;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.SharedConstants;
import net.minecraft.WorldVersion;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.DataVersion;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static com.equilibrium.GlobalModConfig.isSleepChunksAlwaysLoading;
import static com.equilibrium.difficulty_entry.DifficultyEntryGetter.isAnyExtraEntryExisting;
import static com.equilibrium.server_and_client.fog_weather_event.FogWeatherMediator.addFogRandomly;
import static com.equilibrium.server_and_client.server.event.CropIllnessEvent.updateCropBlockPos;
import static com.equilibrium.server_and_client.server.event.SleepChunkLoaderEvents.registerSleepEvents;
import static com.equilibrium.server_and_client.server.moonphase_tasks.MoonPhaseEvent.moonPhaseEvent;
import static com.equilibrium.structure.ModPlacementGenerator.registerModOre;
import static com.equilibrium.util.BooleanStorageUtil.loadWorldInformation;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(OnServerInitialize.MOD_ID)
public class OnServerInitialize {

    //
    public static void init() {
        // 任务在mod加载时初始化,初始化僵尸破坏的方块进度
        scheduler.scheduleAtFixedRate(() -> {
            synchronized (BreakBlockGoal.blockBreakProgressMap) {
                BreakBlockGoal.blockBreakProgressMap.clear();
                System.out.println("Progress map cleared.");
            }
        }, 240, 240, TimeUnit.SECONDS);  // 30秒后首次运行，以后每隔30秒执行一次
    }

    public static void initXpMap() {
        XpHashMap.setXpForLevel(1, 10);
        XpHashMap.setXpForLevel(2, 50);
        XpHashMap.setXpForLevel(3, 100);
        XpHashMap.setXpForLevel(4, 200);
        XpHashMap.setXpForLevel(5, 500);
    }





    public static final String MOD_ID = "miteequilibrium";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final BooleanProperty FERTILIZED = BooleanProperty.create("fertilized");
    public static final IntegerProperty GRASSBLOCK_POLLUTED = IntegerProperty.create("grassblock_polluted", 0, 7);
    public static final BooleanProperty CROP_IS_ILLNESS = BooleanProperty.create("crop_illness");
    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    //服务器状态
    public StateSaverAndLoader serverState;
    public OnServerInitialize(IEventBus modEventBus,ModContainer modContainer){
        modEventBus.addListener(this::registerClassicWorldgen);
        modEventBus.addListener((AddPackFindersEvent event) -> this.registerCorePack(event, modContainer));

        //初始化游戏规则
        DifficultyEntryRegister.initGameRules();
        GameRuleRegister.initGameRules();

        //S->C,发包
        S2CStockChangeGrassColorPacket.registerOnServer();
        S2CIllnessTextureBooleanPacket.registerOnServer();
        S2CGameRuleDifficultyEntrySyncPayloadForBooleanPacket.registerOnServer();
        S2CGameRuleBooleanSimplePacket.registerOnServer();

        //C->S,发包、接收
        C2SClickTimesPacket.registerOnServer();
        C2STriggerContentChangePacket.registerOnServer();
        C2SRequestGameRuleResyncPacket.registerOnServer();

        //DeferredRegister风格下,所有要注册的物品,先触发类加载
        //方块等注册暂时使用@EventBusSubscriber + helper.register方法

        //物品注册
        MaterialItems.ITEMS.register(modEventBus);
        FoodItems.ITEMS.register(modEventBus);
        ArmorItems.ITEMS.register(modEventBus);
        ToolItems.ITEMS.register(modEventBus);
        CoinItems.ITEMS.register(modEventBus);
        MiscellaneousItems.ITEMS.register(modEventBus);
        FishingRods.ITEMS.register(modEventBus);


        //方块物品注册
        AnvilBlocks.ITEMS.register(modEventBus);
        CraftingTableBlocks.ITEMS.register(modEventBus);
        EnchantingTableBlocks.ITEMS.register(modEventBus);
        FurnaceBlocks.ITEMS.register(modEventBus);
        MaterialBlocks.ITEMS.register(modEventBus);
        MiscellaneousBlocks.ITEMS.register(modEventBus);
        OreBlocks.ITEMS.register(modEventBus);

        AnvilBlocks.BLOCKS.register(modEventBus);
        CraftingTableBlocks.BLOCKS.register(modEventBus);
        EnchantingTableBlocks.BLOCKS.register(modEventBus);
        FurnaceBlocks.BLOCKS.register(modEventBus);
        MaterialBlocks.BLOCKS.register(modEventBus);
        MiscellaneousBlocks.BLOCKS.register(modEventBus);
        OreBlocks.BLOCKS.register(modEventBus);

        //物品栏注册
        ModItemGroups.TABS.register(modEventBus);

        // 注册声音事件
        SoundEventRegistry.SOUND_EVENTS.register(modEventBus);

        // 注册矿物(Fabric)
        registerModOre();

        //加载事件监听
        NeoForge.EVENT_BUS.addListener(this::onServerAboutToStart);
        modEventBus.addListener(this::onCommonSetup);


        //注册结构
        StructureRegister.FEATURES.register(modEventBus);

        //效果注册
        RegisterStatusEffect.MOB_EFFECTS.register(modEventBus);
        //熔炉实体注册
        FurnaceEntityRegistry.BLOCK_ENTITY_TYPES.register(modEventBus);

        SharedConstants.CURRENT_VERSION = new WorldVersion() {

            @Override
            public @NotNull DataVersion getDataVersion() {
                return new DataVersion(676767, "MITE:Equilibrium Beta Fabric/NeoForge");
            }

            @Override
            public @NotNull String getId() {
                return "676767";
            }

            @Override
            public @NotNull String getName() {
                return "MITE:Equilibrium Beta v1.2.0_1";
            }

            @Override
            public int getProtocolVersion() {
                return 676767;
            }

            @Override
            public int getPackVersion(@NotNull PackType packType) {
                return packType == PackType.SERVER_DATA ? SharedConstants.DATA_PACK_FORMAT : SharedConstants.RESOURCE_PACK_FORMAT;
            }

            @Override
            public @NotNull Date getBuildTime() {
                return new Date();
            }

            @Override
            public boolean isStable() {
                return true;
            }
        };
    }

    private void registerClassicWorldgen(RegisterEvent event) {
        event.register(Registries.BIOME_SOURCE, ClassicBiomeSource.ID, () -> ClassicBiomeSource.CODEC);
        event.register(Registries.CHUNK_GENERATOR, ClassicBiomeSource.ID, () -> ClassicChunkGenerator.CODEC);
    }

    private void registerCorePack(AddPackFindersEvent event, ModContainer container) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        // 直接指定包 ID，避免 addPackFinders 自动添加 mod/ 前缀，保留两端存档的排序。
        Path root = container.getModInfo().getOwningFile().getFile().findResource("resourcepacks/core");
        Component name = Component.translatableWithFallback("pack.miteequilibrium.core.name", "MITE:Equilibrium | Core");
        Pack pack = Pack.readMetaAndCreate(
                new PackLocationInfo(MOD_ID + ":core", name, PackSource.BUILT_IN, Optional.empty()),
                BuiltInPackSource.fromName(info -> new PathPackResources(info, root)),
                PackType.SERVER_DATA,
                new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack == null) {
            throw new IllegalStateException("Missing built-in data pack: miteequilibrium:core");
        }
        event.addRepositorySource(consumer -> consumer.accept(pack));
    }

    private static final int TICK_INTERVAL = 500; // 每隔500 tick检查一次
    private int tickCount = 0; // 记录当前 tick

    @SubscribeEvent
    //需要进行手动注册到addListener中
    public void onServerAboutToStart(ServerAboutToStartEvent event) {

    }

    /**
     * 在所有注册完成后初始化依赖物品/方块的逻辑
     */
    @SubscribeEvent
    public void onCommonSetup(FMLCommonSetupEvent event) {
        // 此时所有物品、方块均已注册，字段非 null
        event.enqueueWork(CraftingDifficultyHelper::initCraftingDifficulties);
        event.enqueueWork(ModBlockTags::registerModBlockTags);
        event.enqueueWork(ModEntityTags::registerModEntityTags);
        event.enqueueWork(ModItemTags::registerModItemTags);
        event.enqueueWork(GlobalModConfig::initConfig);
        event.enqueueWork(OnServerInitialize::initXpMap);
        event.enqueueWork(BlocksHardnessList::initVanillaBlocksHardnessHashMap);
        event.enqueueWork(BlocksHardnessList::initModBlocksHardnessHashMap);
        event.enqueueWork(DamageSourceRegister::damageSourceInit);




        //注册事件
        PlayerBlockBreakEvents.AFTER.register(BreakBlockEvent.getInstance());
        //只有LivingEntity正确使用了原本继承的onDeath()方法,这里的AFTER_DEATH才会正确被监听
        ServerLivingEntityEvents.AFTER_DEATH.register(ArrowDeathHandler::onDeath);

        //使用物品监听器,能不在这里写就不要在这里写,用物品自带的onUse方法
        //合成金属镐监听器
        CraftingMetalPickAxeCallback.EVENT.register(OnCraftingMetalPickAxe::onCraftingMetalPickAxe);
        //命令注册
        CommandRegistrationCallback.EVENT.register(ServerCommands::registerCommands);


        UseItemCallback.EVENT.register(OnItemUseEvent::onUseItem);

        //移除原版工作台方块,创造模式除外
        UseBlockCallback.EVENT.register(UseBlockActionUtil::canUseVanillaCraftingTable);


        ServerLifecycleEvents.SERVER_STARTED.register(server -> {


            //成就删除
            AdvancementRemover.removeAllMinecraftAdvancements(server.getAdvancements().tree());


            //锁定游戏难度
            server.setDifficultyLocked(true);

            //读取服务器持久状态数据
            serverState = StateSaverAndLoader.getServerState(server);


            CropIllnessEvent.CROP_BLOCK_POS = MapNbtSerializer.fromNbt(
                    serverState.mapNbt2,
                    dis -> {
                        try {
                            return new BlockPos(dis.readInt(), dis.readInt(), dis.readInt());
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    },
                    dis -> {
                        try {
                            return dis.readBoolean();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    },
                    ConcurrentHashMap::new);


            //之前的土地污染map被存在了nbt里,现在把它取出来
            //读取土地污染map

            S2CStockChangeGrassColorPacket.BLOCK_POS_INTEGER_CONCURRENT_HASH_MAP = MapNbtSerializer.fromNbt(
                    serverState.mapNbt1,
                    dis -> {
                        try {
                            return new BlockPos(dis.readInt(), dis.readInt(), dis.readInt());
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    },
                    dis -> {
                        try {
                            return dis.readInt();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    },
                    ConcurrentHashMap::new
            );
        });
        // 注册服务器 tick 事件
        ServerTickEvents.START_SERVER_TICK.register(server -> {

            serverState = StateSaverAndLoader.getServerState(server);

            //加雾
            addFogRandomly(server.overworld());



            //更新服务器状态,在这里修改的所有数据都会被保存
            if (tickCount % (TICK_INTERVAL / 10) == 0) {

                //保存土地污染map,这个map被网络包定义的一个static的map共享,现在把它读取到nbt然后保存,不需要传参因为可以断定要传送的数据位置
                serverState.saveMapNbtToBuffer1();
                //保存生病农作物的map
                serverState.saveMapNbtToBuffer2();

                boolean isGrandStageClear = false;
                Path path = server.getWorldPath(LevelResource.ROOT).normalize().resolve("WorldInformationRecorder.dat");
                BooleanStorageUtil.WorldInformationRecorder worldInformationRecorder = loadWorldInformation(path.toString());
                if (worldInformationRecorder != null && worldInformationRecorder.getIsGrandStageClear()==true) {
                    isGrandStageClear  = true;
                }

                if((isAnyExtraEntryExisting(server,null))&& !isGrandStageClear){
                    server.setDifficulty(Difficulty.HARD,true);
                    boolean allowCommands = server.getWorldData().isAllowCommands();
                    List<ServerPlayer> playerList = server.getPlayerList().getPlayers();
                    boolean isAnyCreativeOrSpectator = playerList.stream().allMatch(player -> player.isCreative()||player.isSpectator());
                    boolean isPlayerExisting = !playerList.isEmpty();
                    if(isPlayerExisting && (allowCommands || isAnyCreativeOrSpectator)){
                        playerList.forEach(serverPlayerEntity -> serverPlayerEntity.displayClientMessage(Component.literal("检测到错误的世界设置,服务器将在不久后强制清除玩家"),true) );
                        new Thread(() -> {
                            try {
                                Thread.sleep(8000);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                return; // 被中断则不再执行后续任务
                            }
                            if (server.isRunning()) {
                                server.execute(() -> {
                                    if (server.isRunning()) {
                                        server.getPlayerList().removeAll();
                                    }
                                });
                            }
                        }).start();
                    }


                }


            }


            // 每隔 TICK_INTERVAL 次 tick 触发一次检查
            tickCount++;
            //获取时间,得到月相,决定是否触发月相事件

            ServerLevel serverOverWorld = moonPhaseEvent(server);
            //护甲更新,玩家游戏模式更新,作物状态更新
            if (tickCount % (TICK_INTERVAL / 10) == 0) {
                for (ServerPlayer serverPlayerEntity : server.getPlayerList().getPlayers()) {
                    UpdateArmorEvent.updatePlayerArmor(serverPlayerEntity);
//					if(serverPlayerEntity.isCreative())
//						serverPlayerEntity.changeGameMode(GameMode.SURVIVAL);
                }
                updateCropBlockPos(serverOverWorld);
            }

            if (tickCount >= TICK_INTERVAL) {
                tickCount = 0; // 重置 tick 计数器
            }
        });



        StructureRegister.addFeatureToBiomes();




        //原版物品修改
        DefaultItemComponentEvents.MODIFY.register(new MaxStackSizeModifier());
        DefaultItemComponentEvents.MODIFY.register(new MaxDamageModifier());
        //食物修改
        event.enqueueWork(FoodComponentModifier::foodComponentModify);
        if (isSleepChunksAlwaysLoading())
            registerSleepEvents();


    }

}

