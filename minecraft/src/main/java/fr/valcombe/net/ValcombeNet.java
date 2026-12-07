package fr.valcombe.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Paquets échangés entre le serveur et le mod client. */
public final class ValcombeNet {
	/** Longueur maximale d'un texte JSON envoyé (vue, Atelier) : au-delà, l'envoi est refusé avant de partir. */
	public static final int MAX = 1 << 20;

	/**
	 * Numéro du protocole entre le serveur et le mod client : paquets et forme de la vue. À augmenter à chaque
	 * changement qui rend un client et un serveur incompatibles ; tant qu'il est le même, deux versions voisines
	 * (0.16.0 et 0.16.1) jouent ensemble sans bandeau d'avertissement.
	 */
	public static final int PROTOCOL = 3;

	/** Serveur → client : la vue de la partie, en JSON. */
	public record ViewPayload(String json) implements CustomPacketPayload {
		public static final Type<ViewPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "view"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ViewPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(MAX), ViewPayload::json, ViewPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Serveur → client : l'Atelier en jeu d'un opérateur (cartes, structures, éditeur), en JSON, ou « null » quand il
	 * n'y a plus droit. À part de la vue : il est gros, et n'est envoyé que quand il change.
	 */
	public record AtelierPayload(String json) implements CustomPacketPayload {
		public static final Type<AtelierPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "atelier"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AtelierPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(MAX), AtelierPayload::json, AtelierPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → serveur : une commande /vc (sans la barre oblique), ex. « vc vote oui ». */
	public record ActionPayload(String command) implements CustomPacketPayload {
		public static final Type<ActionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ActionPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(512), ActionPayload::command, ActionPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Serveur → client : ouvrir un écran (« main », « storyteller », « sheets »…). */
	public record OpenPayload(String screen) implements CustomPacketPayload {
		public static final Type<OpenPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "open"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(64), OpenPayload::screen, OpenPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Serveur → client : une annonce en grand (« Jour 2 », « Le Conteur te montre »), affichée dans un bandeau haute
	 * résolution au lieu du titre de Minecraft.
	 */
	public record BannerPayload(String title, String subtitle) implements CustomPacketPayload {
		public static final Type<BannerPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "bandeau"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BannerPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(256), BannerPayload::title, ByteBufCodecs.stringUtf8(1024),
				BannerPayload::subtitle, BannerPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Serveur → client : la réponse à une action d'un écran du mod (« Choix enregistré. », ou le refus), en JSON :
	 * {@code [{"t": texte, "err": vrai si refus}, ...]}. Le client l'affiche dans l'écran ouvert, ou dans le chat.
	 */
	public record ReplyPayload(String json) implements CustomPacketPayload {
		public static final Type<ReplyPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "reponse"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ReplyPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(MAX), ReplyPayload::json, ReplyPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Serveur → client : l'aperçu vu de dessus d'une carte (couleurs et repères, en JSON), pour l'écran de l'Atelier. */
	public record PreviewPayload(String json) implements CustomPacketPayload {
		public static final Type<PreviewPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "apercu"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PreviewPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(1 << 16), PreviewPayload::json, PreviewPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Serveur → client : la sélection WorldEdit du joueur, dans le monde où il est, pour la dessiner en 3D avec ses
	 * dimensions. Envoyée quand elle change (et vide quand il n'en a plus ici).
	 *
	 * @param shape  forme ({@code cuboide}, {@code polygone}, {@code ellipsoide}, {@code cylindre}, {@code sphere},
	 *               {@code enveloppe}) ; vide : pas de sélection à montrer
	 * @param box    boîte englobante : x, y, z du coin le plus bas puis du plus haut ; vide tant qu'elle est incomplète
	 * @param first  premier point (x, y, z), ou vide
	 * @param second second point (x, y, z), ou vide
	 * @param volume nombre de blocs
	 */
	public record SelectionPayload(String shape, int[] box, int[] first, int[] second, long volume) implements CustomPacketPayload {
		public static final Type<SelectionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "selection"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SelectionPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeUtf(p.shape(), 32);
				buf.writeVarIntArray(p.box());
				buf.writeVarIntArray(p.first());
				buf.writeVarIntArray(p.second());
				buf.writeVarLong(p.volume());
			},
			buf -> new SelectionPayload(buf.readUtf(32), buf.readVarIntArray(6), buf.readVarIntArray(3), buf.readVarIntArray(3),
				buf.readVarLong()));

		/** Rien à montrer. */
		public static final SelectionPayload NONE = new SelectionPayload("", new int[0], new int[0], new int[0], 0);

		public boolean empty() {
			return shape.isEmpty();
		}

		/** Ce qui la distingue d'une autre (pour n'envoyer que les changements). */
		public String signature() {
			return shape + java.util.Arrays.toString(box) + java.util.Arrays.toString(first) + java.util.Arrays.toString(second) + volume;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → serveur : demande la vignette de cette clé (« carte:port », « village:gothique:16:1:oui », « partie:… »). */
	public record VignetteRequestPayload(String key) implements CustomPacketPayload {
		public static final Type<VignetteRequestPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "vignette_demande"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VignetteRequestPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(160), VignetteRequestPayload::key, VignetteRequestPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Serveur → client : une vignette de l'Atelier en jeu (image PNG vue de dessus) et son empreinte. Image vide et
	 * empreinte vide : il n'y en a pas (carte disparue, vignette impossible).
	 */
	public record VignettePayload(String key, String stamp, byte[] png) implements CustomPacketPayload {
		/** Taille d'une vignette, au plus (une image de 512 × 512 pixels pèse bien moins). */
		public static final int MAX_BYTES = 3 * 1024 * 1024;
		public static final Type<VignettePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("valcombe", "vignette"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VignettePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(160), VignettePayload::key, ByteBufCodecs.stringUtf8(64), VignettePayload::stamp,
			ByteBufCodecs.byteArray(MAX_BYTES), VignettePayload::png, VignettePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private ValcombeNet() {
	}

	public static void registerPayloads() {
		PayloadTypeRegistry.clientboundPlay().registerLarge(ViewPayload.TYPE, ViewPayload.CODEC, MAX * 4);
		PayloadTypeRegistry.clientboundPlay().registerLarge(AtelierPayload.TYPE, AtelierPayload.CODEC, MAX * 4);
		PayloadTypeRegistry.clientboundPlay().register(OpenPayload.TYPE, OpenPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BannerPayload.TYPE, BannerPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(ReplyPayload.TYPE, ReplyPayload.CODEC, MAX * 4);
		PayloadTypeRegistry.clientboundPlay().register(PreviewPayload.TYPE, PreviewPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SelectionPayload.TYPE, SelectionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(VignettePayload.TYPE, VignettePayload.CODEC, VignettePayload.MAX_BYTES + 1024);
		PayloadTypeRegistry.serverboundPlay().register(VignetteRequestPayload.TYPE, VignetteRequestPayload.CODEC);
	}
}
