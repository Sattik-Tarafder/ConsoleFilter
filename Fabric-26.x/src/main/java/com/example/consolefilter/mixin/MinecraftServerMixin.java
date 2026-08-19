package com.example.consolefilter.mixin;

import com.example.consolefilter.LogFilter;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public class MinecraftServerMixin {
	@Inject(at = @At("HEAD"), method = "loadLevel")
	private void injectFilter(CallbackInfo ci) {
		try {
			LoggerContext context = (LoggerContext) LogManager.getContext(false);
			context.getConfiguration().getRootLogger().addFilter(new LogFilter());
			context.updateLoggers();
		} catch (Throwable ignored) {}
	}
}
