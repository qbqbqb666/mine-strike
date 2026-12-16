import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

import java.io.File;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.function.Consumer;

public class FpsJsonTest {
    @SuppressWarnings("unchecked")
    static void mixins(IMixinTransformer transformer) throws Exception {
        String name = "com.phasetranscrystal.fpsmatch.core.data.save.ISavePort";
        byte[] code;
        try (var in = FpsJsonTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            code = transformer.transformClassBytes(name, name, in.readAllBytes());
        }
        class Loader extends ClassLoader {
            Class<?> loadPort() { return defineClass(name, code, 0, code.length); }
        }
        Class<?> api = new Loader().loadPort();
        var loaded = new ArrayList<JsonElement>();
        var port = Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api}, (self, method, args) ->
                switch (method.getName()) {
                    case "encodeToJson", "decodeFromJson" -> args[0];
                    case "readHandler" -> (Consumer<JsonElement>) loaded::add;
                    default -> InvocationHandler.invokeDefault(self, method, args);
                });
        var expected = new JsonObject();
        expected.addProperty("Name", "{\"text\":\"中文名\"}");
        expected.addProperty("extra", "🌍 / \\u1234 / é");
        Path dir = Files.createTempDirectory("fps-json-");
        Path file = dir.resolve("test.json");
        try {
            var create = api.getMethod("createNewDataFile", File.class, String.class, Object.class);
            assert Boolean.TRUE.equals(create.invoke(port, dir.toFile(), "test", expected));
            checkFile(file, expected);
            Files.writeString(file, expected.toString());
            var reader = (Consumer<File>) api.getMethod("getReader").invoke(port);
            reader.accept(dir.toFile());
            assert loaded.size() == 1 && loaded.get(0).equals(expected) : "FPSMatch map load failed";
            assert expected.equals(api.getMethod("readSpecificFile", File.class, String.class)
                    .invoke(port, dir.toFile(), "test"));
            var write = api.getMethod("getWriter", Object.class, String.class, boolean.class);
            for (boolean overwrite : new boolean[]{false, true}) {
                ((Consumer<File>) write.invoke(port, expected, "test", overwrite)).accept(dir.toFile());
                checkFile(file, expected);
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
        System.out.println("PASS: FPSMatch UTF-8 reads and ASCII JSON create, merge and overwrite");
    }

    private static void checkFile(Path file, JsonElement expected) throws Exception {
        String text = Files.readString(file);
        assert text.chars().allMatch(c -> c < 128) : "FPSMatch wrote unescaped Unicode";
        assert JsonParser.parseString(text).equals(expected) : "JSON value changed during save";
    }
}
