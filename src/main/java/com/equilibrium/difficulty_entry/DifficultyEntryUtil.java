package com.equilibrium.difficulty_entry;

import com.equilibrium.OnServerInitialize;
import com.equilibrium.network.S2CGameRuleDifficultyEntrySyncPayloadForBooleanPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;

import java.util.Map;

import static com.equilibrium.difficulty_entry.DifficultyEntryRegister.GET_ALL_ENTRY_KEY;

public class DifficultyEntryUtil {

    // 回调函数，在游戏规则发生变化时调用
    public static void onGameRuleChangedForBoolean(MinecraftServer server, GameRules.BooleanValue booleanRule, String ruleId) {
        if (server == null) {
            return;
        }
        // 仅在服务端执行，向所有在线玩家发送针对单个规则的同步包
        boolean ruleValue = booleanRule.get();
        S2CGameRuleDifficultyEntrySyncPayloadForBooleanPacket.S2CGameRuleSyncPayload payload =
                new S2CGameRuleDifficultyEntrySyncPayloadForBooleanPacket.S2CGameRuleSyncPayload(ruleId, ruleValue);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, payload);
        }
        OnServerInitialize.LOGGER.info("GameRule changed callback: {} = {}", ruleId, ruleValue);
    }

    // PlayerManagerMixin 与 C2SRequestGameRuleResyncPacket 中进行了调用
    public static void onPlayerConnectSynchronizingGameRulesForBoolean(ServerPlayer serverPlayerEntity) {
        // 仅在服务端执行，为这名登录的玩家发送所有难度词条的同步包
        GameRules gameRules = serverPlayerEntity.level().getGameRules();
        for (Map.Entry<String, GameRules.Key<GameRules.BooleanValue>> entry : GET_ALL_ENTRY_KEY.entrySet()) {
            String ruleId = entry.getKey();
            boolean ruleValue = gameRules.getRule(entry.getValue()).get();
            S2CGameRuleDifficultyEntrySyncPayloadForBooleanPacket.S2CGameRuleSyncPayload payload =
                    new S2CGameRuleDifficultyEntrySyncPayloadForBooleanPacket.S2CGameRuleSyncPayload(ruleId, ruleValue);
            ServerPlayNetworking.send(serverPlayerEntity, payload);
        }
        OnServerInitialize.LOGGER.info("A player is connecting, synchronizing all difficulty entry game rules.");
    }
}
