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
                        ActionTargetType.SMARTLIFE_DEVICE -> TuyaCloudClient.switchDevice(
                            region = config.tuyaRegion,
                            clientId = config.tuyaClientId,
                            secret = config.tuyaClientSecret,
                            deviceId = binding.target,
                            code = binding.commandOrMethod.ifBlank { "switch_1" },
                            on = slot.defaultCommand == "turnOn"
                        )
                        ActionTargetType.SMARTLIFE_DEVICE -> TuyaCloudClient.switchDevice(
                            region = config.tuyaRegion,
                            clientId = config.tuyaClientId,
                            secret = config.tuyaClientSecret,
                            deviceId = binding.target,
                            code = binding.commandOrMethod.ifBlank { "switch_1" },
                            on = slot.defaultCommand == "turnOn"
                        )
                        ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {
                if (slot == ActionSlot.HEIDENFELD_ON && config.isTuyaConfigured) {
                    val hama = MyDeviceStore.load(context).firstOrNull { it.name.contains("Hama", ignoreCase = true) }
                    if (hama != null) {
                        val st = TuyaCloudClient.deviceStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, hama.id).getOrNull()
                        if (st?.get(hama.switchCode)?.equals("true", ignoreCase = true) != true) {
                            TuyaCloudClient.switchDevice(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, hama.id, hama.switchCode, true)
                            AppLog.add(context, hama.name, "Vor Heiz-Start automatisch eingeschaltet | Grund: Heidenfeld ON", ok = true)
                            kotlinx.coroutines.delay(2500L)
                        }
                    }
                }
                val first = TuyaCloudClient.triggerScene(
                    region = config.tuyaRegion,
                    clientId = config.tuyaClientId,
                    secret = config.tuyaClientSecret,
                    homeId = config.tuyaHomeId,
                    sceneId = binding.target,
                    isV2Rule = binding.commandOrMethod == "v2"
                )
                
                first
            }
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