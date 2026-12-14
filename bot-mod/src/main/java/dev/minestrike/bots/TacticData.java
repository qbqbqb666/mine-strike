package dev.minestrike.bots;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class TacticData {
    static JsonObject load(String name){
        String path="/minestrike-dust2-"+name+".json";
        try(var stream=TacticData.class.getResourceAsStream(path)){
            if(stream==null)throw new IllegalArgumentException(path);
            return JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
}
