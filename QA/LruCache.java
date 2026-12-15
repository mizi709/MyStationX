package android.util;
public class LruCache<K,V>{
 public LruCache(int n){}
 public V get(K key){return null;}
 public V put(K k,V v){return v;}
 protected int sizeOf(K k,V v){return 1;}
}
