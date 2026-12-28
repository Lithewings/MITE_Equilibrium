package com.equilibrium;

import com.equilibrium.worldgen.classic.ClassicBiomeSource;
import com.equilibrium.worldgen.classic.ClassicChunkGenerator;
import com.equilibrium.worldgen.classic.ClassicOreFeature;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import com.equilibrium.block.ModBlocksRegistry;
import com.equilibrium.block.ModBlocksRegistry2;
import com.equilibrium.block.furnace_and_its_entity.FurnaceEntityRegistry;
import com.equilibrium.entity.goal.BreakBlockGoal;
import com.equilibrium.item.*;
import com.equilibrium.block.UseBlockActionUtil;
import com.equilibrium.network.*;
import com.equilibrium.server_and_client.server.event.CropIllnessEvent;
import com.equilibrium.server_and_client.server.event.UpdateArmorEvent;
import com.equilibrium.server_and_client.server.command.ServerCommands;
import com.equilibrium.server_and_client.server.event.CraftingMetalPickAxeCallback;
import com.equilibrium.server_and_client.server.event.OnCraftingMetalPickAxe;
import com.equilibrium.server_and_client.server.event.OnItemUseEvent;
import com.equilibrium.server_and_client.server.event.break_block_strategy.BreakBlockEvent;
import com.equilibrium.server_and_client.server.persistent_state.MapNbtSerializer;
import com.equilibrium.server_and_client.server.persistent_state.StateSaverAndLoader;
import com.equilibrium.util.AdvancementRemover;
import com.equilibrium.util.BooleanStorageUtil;
import com.equilibrium.util.XpHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.GameVersion;
import net.minecraft.SaveVersion;
import net.minecraft.SharedConstants;
import net.minecraft.resource.ResourceType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.text.Text;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static com.equilibrium.DamageSourceRegister.damageSourceInit;
import static com.equilibrium.GlobalModConfig.isSleepChunksAlwaysLoading;
import static com.equilibrium.block.CraftingDifficultyHelper.initCraftingDifficulties;
import static com.equilibrium.block.enchanting_table.ModBlockEntityTypes.modBlockEntityTypesInit;
import static com.equilibrium.block.ModBlockScreenTypesRegister.registerScreenHandlers;
import static com.equilibrium.block.reference.BlocksHardnessList.initModBlocksHardnessHashMap;
import static com.equilibrium.block.reference.BlocksHardnessList.initVanillaBlocksHardnessHashMap;
import static com.equilibrium.common_gamerules.GameRuleRegister.initGameRules;
import static com.equilibrium.difficulty_entry.DifficultyEntryGetter.isAnyExtraEntryExisting;
import static com.equilibrium.difficulty_entry.DifficultyEntryRegister.initDifficultyEntryGameRules;
import static com.equilibrium.entity.ModEntities.registerModEntities;
import static com.equilibrium.entity.ModSpawnRestriction.registerModSpawnRestriction;
import static com.equilibrium.difficulty_entry_screen.DifficultyEntryScreenRegistrations.initGameScreenOnServer;
import static com.equilibrium.entity.arrow_attach.ArrowDeathHandler.registerArrowsDropEvents;
import static com.equilibrium.item.Armors.registerArmors;
import static com.equilibrium.item.ItemComponentModifier.foodComponentModify;
import static com.equilibrium.item.Metal.registerModItemRaw;
import static com.equilibrium.item.extend_item.CoinItems.registerCoinItems;
import static com.equilibrium.item.fishrod.FishingRods.registerModItemFishingRods;
import static com.equilibrium.item.food.FoodOrFarmItems.registerFoodItems;
import static com.equilibrium.server_and_client.fog_weather_event.FogWeatherMediator.addFogRandomly;
import static com.equilibrium.server_and_client.server.event.CropIllnessEvent.updateCropBlockPos;
import static com.equilibrium.server_and_client.server.SoundEventRegistry.registrySoundEvents;
import static com.equilibrium.server_and_client.server.event.SleepChunkLoaderEvents.registerSleepEvents;
import static com.equilibrium.server_and_client.server.moonphase_tasks.MoonPhaseEvent.moonPhaseEvent;
import static com.equilibrium.status.RegisterStatusEffect.registerStatusEffects;
import static com.equilibrium.structure.ModPlacementGenerator.registerModOre;
import static com.equilibrium.structure.StructureRegister.registerStructure;
import static com.equilibrium.tags.ModBlockTags.registerModBlockTags;
import static com.equilibrium.tags.ModEntityTags.registerModEntityTags;
import static com.equilibrium.tags.ModItemTags.registerModItemTags;
import static com.equilibrium.util.BooleanStorageUtil.loadWorldInformation;


public class OnServerInitialize implements ModInitializer {

    public static final String MOD_ID = "miteequilibrium";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);


    //服务器状态
    public StateSaverAndLoader serverState;

    public static final BooleanProperty FERTILIZED = BooleanProperty.of("fertilized");

    public static final IntProperty GRASSBLOCK_POLLUTED = IntProperty.of("grassblock_polluted", 0, 7);

    public static final BooleanProperty CROP_IS_ILLNESS = BooleanProperty.of("crop_illness");

    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);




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


    private static final int TICK_INTERVAL = 500; // 每隔500 tick检查一次
    private int tickCount = 0; // 记录当前 tick



    @Override
    public void onInitialize() {


        SharedConstants.gameVersion = new GameVersion() {
            @Override
            public SaveVersion getSaveVersion() {
                return new SaveVersion(676767, "MITE:Equilibrium Beta Fabric/NeoForge");
            }

            @Override
            public String getId() {
                return "676767";
            }

            @Override
            public String getName() {
                return "MITE:Equilibrium Beta v1.2.0_1";
            }

            @Override
            public int getProtocolVersion() {
                return 676767;
            }

            @Override
            public int getResourceVersion(ResourceType type) {
                return type == ResourceType.SERVER_DATA ? SharedConstants.DATA_PACK_VERSION : SharedConstants.RESOURCE_PACK_VERSION;
            }

            @Override
            public Date getBuildTime() {
                return new Date();
            }

            @Override
            public boolean isStable() {
                return true;
            }
        };
        Registry.register(Registries.BIOME_SOURCE, ClassicBiomeSource.ID, ClassicBiomeSource.CODEC);
        Registry.register(Registries.CHUNK_GENERATOR, ClassicBiomeSource.ID, ClassicChunkGenerator.CODEC);
        Registry.register(Registries.FEATURE, Identifier.of(MOD_ID, "classic_ores"), new ClassicOreFeature());

        // 核心包提供维度、群系等注册项，必须启用。玩家仍可调整它与其他数据包的优先级。
        if (!ResourceManagerHelper.registerBuiltinResourcePack(
                Identifier.of(MOD_ID, "core"),
                FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow(),
                Text.translatableWithFallback("pack.miteequilibrium.core.name", "MITE:Equilibrium | Core"),
                ResourcePackActivationType.ALWAYS_ENABLED)) {
            throw new IllegalStateException("Missing built-in data pack: miteequilibrium:core");
        }

        //难度词条
        initDifficultyEntryGameRules();

        //原版物品修改
        DefaultItemComponentEvents.MODIFY.register(new VanillaItemModifier());


        ServerLifecycleEvents.SERVER_STARTED.register(server -> {


            //成就删除
            AdvancementRemover.removeAllMinecraftAdvancements(server.getAdvancementLoader().getManager());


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
            //加雾
            addFogRandomly(server.getOverworld());

            serverState = StateSaverAndLoader.getServerState(server);

            //更新服务器状态,在这里修改的所有数据都会被保存
            if (tickCount % (TICK_INTERVAL / 10) == 0) {

                //保存土地污染map,这个map被网络包定义的一个static的map共享,现在把它读取到nbt然后保存,不需要传参因为可以断定要传送的数据位置
                serverState.saveMapNbtToBuffer1();
                //保存生病农作物的map
                serverState.saveMapNbtToBuffer2();

                boolean isGrandStageClear = false;
                Path path = server.getSavePath(WorldSavePath.ROOT).normalize().resolve("WorldInformationRecorder.dat");
                BooleanStorageUtil.WorldInformationRecorder worldInformationRecorder = loadWorldInformation(path.toString());
                if (worldInformationRecorder != null && worldInformationRecorder.getIsGrandStageClear()==true) {
                    isGrandStageClear  = true;
                }

                if((isAnyExtraEntryExisting(server,null))&& !isGrandStageClear){
                    server.setDifficulty(Difficulty.HARD,true);
                    boolean allowCommands = server.getSaveProperties().areCommandsAllowed();
                    List<ServerPlayerEntity> playerList = server.getPlayerManager().getPlayerList();
                    boolean isAnyCreativeOrSpectator = playerList.stream().allMatch(player -> player.isCreative()||player.isSpectator());
                    boolean isPlayerExisting = !playerList.isEmpty();
                    if(isPlayerExisting && (allowCommands || isAnyCreativeOrSpectator)){
                        playerList.forEach(serverPlayerEntity -> serverPlayerEntity.sendMessage(Text.of("检测到错误的世界设置,服务器将在不久后强制清除玩家"),true) );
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
                                        server.getPlayerManager().disconnectAllPlayers();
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

            ServerWorld serverOverWorld = moonPhaseEvent(server);
            //护甲更新,玩家游戏模式更新,作物状态更新
            if (tickCount % (TICK_INTERVAL / 10) == 0) {
                for (ServerPlayerEntity serverPlayerEntity : server.getPlayerManager().getPlayerList()) {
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
        //使用物品监听器,能不在这里写就不要在这里写,用物品自带的onUse方法


        UseItemCallback.EVENT.register(OnItemUseEvent::onUseItem);


        //移除原版工作台方块,创造模式除外
        UseBlockCallback.EVENT.register(UseBlockActionUtil::canUseVanillaCraftingTable);


//        //结构注册
        registerStructure();

        //自定义伤害源
        damageSourceInit();

        //食物修改
        foodComponentModify();


        //生成限制
        registerModSpawnRestriction();

        //xp映射表
        initXpMap();


        //S->C,发包
        S2CStockChangeGrassColorPacket.registerOnServer();
        S2CIllnessTextureBooleanPacket.registerOnServer();
        S2CGameRuleDifficultyEntrySyncPayloadForBooleanPacket.registerOnServer();
        S2CGameRuleBooleanSimplePacket.registerOnServer();

        //C->S,发包、接收
        C2SClickTimesPacket.registerOnServer();
        C2STriggerContentChangePacket.registerOnServer();
        //客户端请求重发全部游戏规则(换世界实例后补同步)
        C2SRequestGameRuleResyncPacket.registerOnServer();


        //合成金属镐监听器
        CraftingMetalPickAxeCallback.EVENT.register(OnCraftingMetalPickAxe::onCraftingMetalPickAxe);
        //命令注册
        CommandRegistrationCallback.EVENT.register(ServerCommands::registerCommands);


        //僵尸破坏方块进度列表
        init();
        //护甲添加
        registerArmors();
        //物品栏添加
        ModItemGroup.registerModItemGroup();
        //模组杂项物品添加
        OtherItems.registerModItems();
        //方块添加测试
        ModBlocksRegistry.registerModBlocks();
        //以下开始正式添加物品:

        //食物
        registerFoodItems();
        //添加硬币物品
        registerCoinItems();
        //添加工具物品
        Tools.registerModItemTools();
        //添加锭
        Metal.registerModItemIngots();
        //添加金属颗粒
        Metal.registerModItemNuggets();
        //粗矿
        registerModItemRaw();


        //注册矿物
        registerModOre();


        //注册实体
        registerModEntities();

        //注册事件
        PlayerBlockBreakEvents.AFTER.register(BreakBlockEvent.getInstance());
        if (isSleepChunksAlwaysLoading())
            registerSleepEvents();
        //创建标签
        registerModBlockTags();
        registerModItemTags();
        registerModEntityTags();
        //注册(药水)效果
        registerStatusEffects();
        registerScreenHandlers();

        ModBlocksRegistry2.registerBlocks();
        ModBlocksRegistry2.registerBlockItems();
        ModBlocksRegistry2.registerFuels();

        initVanillaBlocksHardnessHashMap();
        initModBlocksHardnessHashMap();
        initCraftingDifficulties();

        FurnaceEntityRegistry.init();

        registrySoundEvents();
        modBlockEntityTypesInit();

        initGameRules();

        initGameScreenOnServer();


        registerArrowsDropEvents();
        registerModItemFishingRods();

        LOGGER.info("Hello Fabric world!");
    }


}
