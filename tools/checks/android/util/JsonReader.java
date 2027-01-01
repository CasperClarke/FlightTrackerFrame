package android.util;

import java.io.BufferedReader;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.stream.Collectors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Android's, for the checks: the same calls, over org.json. It reads everything at once, so it says nothing about memory. */
public class JsonReader {
    private static final Object OBJECT = new Object(), ARRAY = new Object();  // Where one ends.
    private static final class Name { final String s; Name(String s) { this.s = s; } }
    private final ArrayDeque<Object> ahead = new ArrayDeque<>();

    public JsonReader(Reader in) throws JSONException { ahead.push(new JSONTokener(new BufferedReader(in).lines().collect(Collectors.joining("\n"))).nextValue()); }

    public JsonToken peek() {
        Object t = ahead.peek();
        return t == null ? JsonToken.END_DOCUMENT : t == OBJECT ? JsonToken.END_OBJECT : t == ARRAY ? JsonToken.END_ARRAY : t instanceof Name ? JsonToken.NAME
            : t instanceof JSONObject ? JsonToken.BEGIN_OBJECT : t instanceof JSONArray ? JsonToken.BEGIN_ARRAY : t instanceof String ? JsonToken.STRING
            : t instanceof Number ? JsonToken.NUMBER : t instanceof Boolean ? JsonToken.BOOLEAN : JsonToken.NULL;
    }

    private Object take(JsonToken wanted) { if (peek() != wanted) throw new IllegalStateException("wanted " + wanted + ", is " + peek()); return ahead.pop(); }

    public void beginObject() throws JSONException {
        JSONObject o = (JSONObject) take(JsonToken.BEGIN_OBJECT);
        ahead.push(OBJECT);
        for (Iterator<?> i = o.keys(); i.hasNext(); ) { String k = (String) i.next(); ahead.push(o.get(k)); ahead.push(new Name(k)); }
    }

    public void beginArray() throws JSONException {
        JSONArray a = (JSONArray) take(JsonToken.BEGIN_ARRAY);
        ahead.push(ARRAY);
        for (int i = a.length() - 1; i >= 0; i--) ahead.push(a.get(i));
    }

    public void endObject() { take(JsonToken.END_OBJECT); }
    public void endArray() { take(JsonToken.END_ARRAY); }
    public boolean hasNext() { JsonToken t = peek(); return t != JsonToken.END_ARRAY && t != JsonToken.END_OBJECT; }
    public String nextName() { return ((Name) take(JsonToken.NAME)).s; }
    public String nextString() { return peek() == JsonToken.NUMBER ? ahead.pop().toString() : (String) take(JsonToken.STRING); }
    public boolean nextBoolean() { return (Boolean) take(JsonToken.BOOLEAN); }
    public void nextNull() { take(JsonToken.NULL); }
    public void skipValue() { if (ahead.pop() instanceof Name) ahead.pop(); }
}
