package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.util.NavigableSet;
import java.util.concurrent.ConcurrentMap;

public interface TConcurrentNavigableMap<K, V> extends ConcurrentMap<K, V>, java.util.NavigableMap<K, V> {
	@Override TConcurrentNavigableMap<K, V> subMap(K from, boolean fromIn, K to, boolean toIn);
	@Override TConcurrentNavigableMap<K, V> headMap(K to, boolean in);
	@Override TConcurrentNavigableMap<K, V> tailMap(K from, boolean in);
	@Override TConcurrentNavigableMap<K, V> subMap(K from, K to);
	@Override TConcurrentNavigableMap<K, V> headMap(K to);
	@Override TConcurrentNavigableMap<K, V> tailMap(K from);
	@Override TConcurrentNavigableMap<K, V> descendingMap();
	@Override NavigableSet<K> navigableKeySet();
	@Override NavigableSet<K> keySet();
	@Override NavigableSet<K> descendingKeySet();
}
