package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.ModelRotation;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class OikosClient implements ClientModInitializer {
    private static final String SUFFIX = "_leather_bookshelf";

    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(OikosClient::registerModels);
    }

    private static void registerModels(ModelLoadingPlugin.Context context) {
        // Each reload shares every rotated book bank and seam across both woods.
        Map<Direction, BookshelfModel.Bank> books = new ConcurrentHashMap<>();
        Map<String, Sprite[]> tiles = new ConcurrentHashMap<>();
        Renderer renderer = RendererAccess.INSTANCE.getRenderer();
        for (int i = 0; i < Synapheia.LAYOUTS; i++) {
            context.addModels(bookId(i), jointId(i, "left"), jointId(i, "right"));
        }
        context.modifyModelAfterBake().register((model, bake) -> {
            if (model == null || !(bake.id() instanceof ModelIdentifier id)
                    || !Oikos.MOD_ID.equals(id.getNamespace()) || !id.getPath().endsWith(SUFFIX)
                    || !id.getVariant().startsWith("facing=")) {
                return model;
            }
            Direction front = Direction.byName(id.getVariant().substring("facing=".length()));
            if (front == null || front.getAxis() == Direction.Axis.Y) {
                return model;
            }
            String wood = id.getPath().substring(0, id.getPath().length() - SUFFIX.length());
            return new BookshelfModel(model, front, renderer,
                    tiles.computeIfAbsent(wood, key -> loadTiles(key, bake.textureGetter())),
                    books.computeIfAbsent(front, side -> bakeBooks(side, bake.baker(), renderer)),
                    books.computeIfAbsent(front.getOpposite(), side -> bakeBooks(side, bake.baker(), renderer)));
        });
    }

    private static Identifier bookId(int layout) {
        return new Identifier(Oikos.MOD_ID, "block/books/" + layout);
    }

    private static Identifier jointId(int layout, String end) {
        return new Identifier(Oikos.MOD_ID, "block/join/" + layout + "_" + end);
    }

    private static Sprite[] loadTiles(String wood, Function<SpriteIdentifier, Sprite> textureGetter) {
        Sprite[] tiles = new Sprite[Synapheia.TILES];
        for (int i = 0; i < tiles.length; i++) {
            Identifier texture = new Identifier(Oikos.MOD_ID, "block/" + wood + "/" + i);
            tiles[i] = textureGetter.apply(new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, texture));
        }
        return tiles;
    }

    static ModelRotation rotation(Direction side) {
        return switch (side) {
            case NORTH -> ModelRotation.X0_Y0;
            case EAST -> ModelRotation.X0_Y90;
            case SOUTH -> ModelRotation.X0_Y180;
            case WEST -> ModelRotation.X0_Y270;
            default -> throw new IllegalArgumentException("Books face horizontally");
        };
    }

    private static BookshelfModel.Bank bakeBooks(Direction side, Baker baker, Renderer renderer) {
        var bank = new BookshelfModel.Books[Synapheia.LAYOUTS];
        var left = new BookshelfModel.Books[Synapheia.LAYOUTS];
        var right = new BookshelfModel.Books[Synapheia.LAYOUTS];
        ModelRotation rotation = rotation(side);
        for (int i = 0; i < bank.length; i++) {
            bank[i] = BookshelfModel.Books.bake(baker.bake(bookId(i), rotation), renderer);
            if (renderer != null) {
                left[i] = BookshelfModel.Books.bake(baker.bake(jointId(i, "left"), rotation), renderer);
                right[i] = BookshelfModel.Books.bake(baker.bake(jointId(i, "right"), rotation), renderer);
            }
        }
        return new BookshelfModel.Bank(bank, left, right);
    }
}
