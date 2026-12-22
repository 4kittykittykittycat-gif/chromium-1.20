package chromium.jdkx.plugin;

import org.teavm.vm.spi.After;
import org.teavm.vm.spi.TeaVMHost;
import org.teavm.vm.spi.TeaVMPlugin;

/** Chromium Client: adds Java library methods the browser build lacks (see ChromiumJdkExtras). */
/* Runs after teavm-compat's plugin, so where that one only adds a throwing stand-in, the working method here replaces it. */
@After(net.lax1dude.eaglercraft.v1_8.teavmcompat.plugin.EaglerTeaVMCompatPlugin.class)
public class ChromiumJdkExtrasPlugin implements TeaVMPlugin {
	@Override
	public void install(TeaVMHost host) {
		host.add(new ChromiumJdkExtras());
	}
}
