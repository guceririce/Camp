package de.pr.camp

import android.content.Context

/** Führt eine belegte Aktion (Button-Slot) aus, unabhängig von der Oberfläche. */
object ActionRunner {

    suspend fun run(context: Context, slot: ActionSlot): Result<String> {
        val config = CockpitConfigStore.load(context)
        val binding = config.actions[slot]
            ?: return Result.failure(IllegalStateException("${slot.titleDe}: nicht belegt"))
        if (!binding.isConfigured) {
            return Result.failure(IllegalStateException("${slot.titleDe}: nicht belegt"))
        }

        return when (binding.type) {
            ActionTargetType.SMARTLIFE_CLOUD_SCENE -> TuyaCloudClient.triggerScene(
                region = config.tuyaRegion,
                clientId = config.tuyaClientId,
                secret = config.tuyaClientSecret,
                homeId = config.tuyaHomeId,
                sceneId = binding.target,
                isV2Rule = binding.commandOrMethod == "v2"
            )
            ActionTargetType.WEBHOOK -> SwitchBotClient.sendWebhook(
                url = binding.target,
                method = binding.commandOrMethod.ifBlank { "POST" }
            )
            ActionTargetType.SWITCHBOT_DEVICE,
            ActionTargetType.SWITCHBOT_IR -> SwitchBotClient.sendDeviceCommand(
                token = config.switchBotToken,
                secret = config.switchBotSecret,
                deviceId = binding.target,
                command = binding.commandOrMethod.ifBlank { slot.defaultCommand },
                commandType = "command"
            )
            ActionTargetType.SWITCHBOT_SCENE -> SwitchBotClient.executeScene(
                token = config.switchBotToken,
                secret = config.switchBotSecret,
                sceneId = binding.target
            )
            ActionTargetType.LAUNCH_APP,
            ActionTargetType.NONE -> Result.failure(
                IllegalStateException("${slot.titleDe}: diese Aktion kann nicht automatisch laufen")
            )
        }
    }
}