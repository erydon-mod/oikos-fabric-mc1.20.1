package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.BakedModel;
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
    private static final Identifier PULL = new Identifier(Oikos.MOD_ID, "block/door_pull");

    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(OikosClient::registerModels);
    }

    private static void registerModels(ModelLoadingPlugin.Context context) {
        // Each reload shares every rotated book bank and seam across both woods.
        Map<Direction, BookshelfModel.Bank> books = new ConcurrentHashMap<>();
        Map<String, Sprite[]> tiles = new ConcurrentHashMap<>();
        record Case(String wood, Direction facing) {}
        Map<Case, BookshelfModel> closed = new ConcurrentHashMap<>();
        Map<Case, OpenDoorModel> open = new ConcurrentHashMap<>();
        Map<String, DoorLeaves> leaves = new ConcurrentHashMap<>();
        Map<Direction, BakedModel> pulls = new ConcurrentHashMap<>();
        Renderer renderer = RendererAccess.INSTANCE.getRenderer();
        context.addModels(PULL, jointId(Synapheia.LAYOUTS, "left"), jointId(Synapheia.LAYOUTS, "right"));
        for (int i = 0; i < Synapheia.LAYOUTS; i++) {
            context.addModels(bookId(i), jointId(i, "left"), jointId(i, "right"));
        }
        context.modifyModelAfterBake().register((model, bake) -> {
            if (model == null || !(bake.id() instanceof ModelIdentifier id)
                    || !Oikos.MOD_ID.equals(id.getNamespace()) || !id.getVariant().startsWith("facing=")) {
                return model;
            }
            String path = id.getPath();
            boolean door = path.endsWith(SUFFIX + "_door");
            if (!door && !path.endsWith(SUFFIX)) return model;
            int comma = id.getVariant().indexOf(',');
            Direction front = Direction.byName(id.getVariant().substring("facing=".length(),
                    comma < 0 ? id.getVariant().length() : comma));
            if (front == null || front.getAxis() == Direction.Axis.Y) {
                return model;
            }
            String wood = path.substring(0, path.indexOf(SUFFIX));
            Sprite[] grain = tiles.computeIfAbsent(wood, key -> loadTiles(key, bake.textureGetter()));
            if (door && id.getVariant().contains(",open=true")) {
                return open.computeIfAbsent(new Case(wood, front), key -> {
                    DoorLeaves panels = renderer == null ? null : leaves.computeIfAbsent(wood, species ->
                            new DoorLeaves(bake.baker().bake(new Identifier(Oikos.MOD_ID, "block/" + species + SUFFIX),
                                    ModelRotation.X0_Y0), renderer, grain,
                                    books.computeIfAbsent(Direction.NORTH, side -> bakeBooks(side, bake.baker(), renderer)),
                                    books.computeIfAbsent(Direction.SOUTH, side -> bakeBooks(side, bake.baker(), renderer)),
                                    pulls.computeIfAbsent(Direction.NORTH, axis -> bake.baker().bake(PULL, rotation(axis)))));
                    return new OpenDoorModel(model, renderer, grain, panels);
                });
            }
            // A closed door uses the very same cabinet and book meshes as the shelf.
            BakedModel pull = pulls.computeIfAbsent(BookshelfModel.pullFacing(front),
                    axis -> bake.baker().bake(PULL, rotation(axis)));
            return closed.computeIfAbsent(new Case(wood, front), key -> new BookshelfModel(model, front, renderer, grain,
                    books.computeIfAbsent(front, side -> bakeBooks(side, bake.baker(), renderer)),
                    books.computeIfAbsent(front.getOpposite(), side -> bakeBooks(side, bake.baker(), renderer)), pull));
        });
    }

    private static Identifier bookId(int layout) {
        return new Identifier(Oikos.MOD_ID, "block/books/" + layout);
    }

    private static Identifier jointId(int layout, String end) {
        String name = layout == Synapheia.LAYOUTS ? "edge" : Integer.toString(layout);
        return new Identifier(Oikos.MOD_ID, "block/join/" + name + "_" + end);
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
        var left = new BookshelfModel.Books[Synapheia.LAYOUTS + 1];
        var right = new BookshelfModel.Books[Synapheia.LAYOUTS + 1];
        ModelRotation rotation = rotation(side);
        for (int i = 0; i < bank.length; i++) {
            bank[i] = BookshelfModel.Books.bake(baker.bake(bookId(i), rotation), renderer);
        }
        if (renderer != null) {
            for (int i = 0; i < left.length; i++) {
                left[i] = BookshelfModel.Books.bake(baker.bake(jointId(i, "left"), rotation), renderer);
                right[i] = BookshelfModel.Books.bake(baker.bake(jointId(i, "right"), rotation), renderer);
            }
        }
        return new BookshelfModel.Bank(bank, left, right);
    }
}
