package dev.travelboy.arbordynamica.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import org.labellum.mc.dttfc.client.DTTFCSeasonalLeavesModelGeometry;

/**
 * Seasonal leaves for AFC's trees. Dynamic Trees TFC's own {@code dttfc:seasonal_leaves} loader looks the wood up
 * in TFC's wood list, which has no AFC woods, so it can't be used for them. This loader reads the two values it
 * needs (conifer, flower offset, taken from AFC) straight from the model file and builds Dynamic Trees TFC's own
 * model with them, so AFC leaves change with the seasons exactly as TFC's do.
 */
public final class SeasonalLeavesModelLoader implements IGeometryLoader<DTTFCSeasonalLeavesModelGeometry> {
    @Override
    public DTTFCSeasonalLeavesModelGeometry read(JsonObject json, JsonDeserializationContext context) throws JsonParseException {
        return new DTTFCSeasonalLeavesModelGeometry(
            model(json, context, "dense_leaves"),
            model(json, context, "sparse_leaves"),
            model(json, context, "bare"),
            model(json, context, "blooming"),
            GsonHelper.getAsBoolean(json, "conifer", false),
            GsonHelper.getAsFloat(json, "flower_offset", 0f)
        );
    }

    private static BlockModel model(JsonObject json, JsonDeserializationContext context, String key) {
        JsonElement element = json.get(key);
        if (element == null || !element.isJsonObject()) {
            throw new JsonParseException("Arbor Dynamica seasonal leaves model needs a model object \"" + key + "\"");
        }
        return context.deserialize(element, BlockModel.class);
    }
}
