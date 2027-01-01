package io.github.codeonigiri.urv.mc.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

//? if >=1.21 {
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}

//? if fabric {
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if >=1.21 {
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//?} else {
/*import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
*///?}
//?} elif forge {
/*import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
*///?} elif neoforge {
/*import net.minecraft.network.ConnectionProtocol;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
*///?}

public final class PlatformNetwork {
    private static final ResourceLocation ID = ResourceLocation.tryParse("universal_recipe_viewer:transfer");
    private static final int MAX_ID_LENGTH = 256;
    //? if forge {
    /*private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(ID, () -> PROTOCOL,
            PlatformNetwork::accepts, PlatformNetwork::accepts);

    private static boolean accepts(String remote) {
        return PROTOCOL.equals(remote) || NetworkRegistry.ABSENT.version().equals(remote)
                || NetworkRegistry.ACCEPTVANILLA.equals(remote);
    }
    *///?}

    private PlatformNetwork() {}

    //? if neoforge {
    /*public static void register(IEventBus bus) {
        bus.addListener(PlatformNetwork::registerPayload);
    }

    private static void registerPayload(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TransferPacket.TYPE, TransferPacket.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                RecipeTransferExecutor.execute(player, packet.categoryId, packet.recipeId, packet.maxTransfer);
            }
        });
    }
    *///?} else {
    public static void register() {
        //? if fabric && >=1.21 {
        PayloadTypeRegistry.playC2S().register(TransferPacket.TYPE, TransferPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TransferPacket.TYPE, (packet, context) ->
                RecipeTransferExecutor.execute(context.player(), packet.categoryId, packet.recipeId, packet.maxTransfer));
        //?} elif fabric {
        /*ServerPlayNetworking.registerGlobalReceiver(ID, (server, player, handler, buffer, sender) -> {
            TransferPacket packet = TransferPacket.read(buffer);
            server.execute(() -> RecipeTransferExecutor.execute(player, packet.categoryId, packet.recipeId, packet.maxTransfer));
        });
        *///?} elif forge {
        /*CHANNEL.registerMessage(0, TransferPacket.class, TransferPacket::write, TransferPacket::read, (packet, supplier) -> {
            var context = supplier.get();
            var player = context.getSender();
            if (player != null) context.enqueueWork(() ->
                    RecipeTransferExecutor.execute(player, packet.categoryId, packet.recipeId, packet.maxTransfer));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        *///?}
    }
    //?}

    public static boolean canSendTransfer() {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        //? if fabric {
        return ClientPlayNetworking.canSend(ID);
        //?} elif forge {
        /*return CHANNEL.isRemotePresent(connection.getConnection());
        *///?} elif neoforge {
        /*return NetworkRegistry.hasChannel(connection.getConnection(), ConnectionProtocol.PLAY, ID);
        *///?}
    }

    public static boolean sendTransfer(String categoryId, String recipeId, boolean maxTransfer) {
        if (categoryId == null || categoryId.isBlank() || categoryId.length() > MAX_ID_LENGTH
                || recipeId == null || recipeId.isBlank() || recipeId.length() > MAX_ID_LENGTH || !canSendTransfer()) {
            return false;
        }
        var packet = new TransferPacket(categoryId, recipeId, maxTransfer);
        //? if fabric && >=1.21 {
        ClientPlayNetworking.send(packet);
        //?} elif fabric {
        /*FriendlyByteBuf buffer = PacketByteBufs.create();
        packet.write(buffer);
        ClientPlayNetworking.send(ID, buffer);
        *///?} elif forge {
        /*CHANNEL.sendToServer(packet);
        *///?} elif neoforge {
        /*PacketDistributor.sendToServer(packet);
        *///?}
        return true;
    }

    private record TransferPacket(String categoryId, String recipeId, boolean maxTransfer)
            //? if >=1.21 {
            implements CustomPacketPayload
            //?}
    {
        //? if >=1.21 {
        private static final Type<TransferPacket> TYPE = new Type<>(ID);
        private static final StreamCodec<FriendlyByteBuf, TransferPacket> CODEC =
                StreamCodec.ofMember(TransferPacket::write, TransferPacket::read);

        @Override
        public Type<TransferPacket> type() {
            return TYPE;
        }
        //?}

        static TransferPacket read(FriendlyByteBuf buffer) {
            return new TransferPacket(buffer.readUtf(MAX_ID_LENGTH), buffer.readUtf(MAX_ID_LENGTH), buffer.readBoolean());
        }

        void write(FriendlyByteBuf buffer) {
            buffer.writeUtf(categoryId, MAX_ID_LENGTH);
            buffer.writeUtf(recipeId, MAX_ID_LENGTH);
            buffer.writeBoolean(maxTransfer);
        }
    }
}
