package android.util;

/** Android's own only works on Android. */
public class SparseArray<E> {
    private final java.util.Map<Integer, E> all = new java.util.HashMap<>();
    public E get(int key) { return all.get(key); }
    public void put(int key, E value) { all.put(key, value); }
    public void clear() { all.clear(); }
    public int size() { return all.size(); }
}
