package de.bindsoptimizer.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
	@Accessor("clickCount")
	int bindsoptimizer$getClickCount();

	@Accessor("clickCount")
	void bindsoptimizer$setClickCount(int value);
}
