package io.farshores.client;

import io.farshores.FarShores;
import io.farshores.deep.Lanternjaw;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Mostly mouth. The boxes here and their places on the texture are matched by tools/make_textures.py. */
final class LanternjawModel extends HierarchicalModel<Lanternjaw> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(FarShores.id("lanternjaw"), "main");

	private final ModelPart root;
	private final ModelPart jaw;
	private final ModelPart head;
	private final ModelPart tail;
	private final ModelPart tailFin;
	private final ModelPart rightFin;
	private final ModelPart leftFin;
	private final ModelPart stalk;
	private final ModelPart line;
	private final ModelPart lure;

	LanternjawModel(ModelPart root) {
		this.root = root;
		ModelPart body = root.getChild("body");
		this.head = body.getChild("head");
		this.jaw = body.getChild("jaw");
		this.tail = body.getChild("tail");
		this.tailFin = this.tail.getChild("tail_fin");
		this.rightFin = body.getChild("right_fin");
		this.leftFin = body.getChild("left_fin");
		this.stalk = this.head.getChild("stalk");
		this.line = this.stalk.getChild("line");
		this.lure = this.line.getChild("lure");
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7, -7, -6, 14, 13, 16), PartPose.offset(0, 14, 0));
		PartDefinition head = body.addOrReplaceChild(
			"head", CubeListBuilder.create().texOffs(0, 29).addBox(-8, -7, -9, 16, 10, 9).texOffs(64, 56).addBox(-7, 3, -8.5F, 14, 5, 0), PartPose.offset(0, 0, -5)
		);
		body.addOrReplaceChild(
			"jaw", CubeListBuilder.create().texOffs(0, 48).addBox(-8, 0, -10, 16, 4, 10).texOffs(96, 56).addBox(-7, -5, -9.5F, 14, 5, 0), PartPose.offset(0, 3, -4)
		);
		PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(64, 0).addBox(-4, -4, 0, 8, 8, 9), PartPose.offset(0, -1, 9));
		tail.addOrReplaceChild("tail_fin", CubeListBuilder.create().texOffs(64, 18).addBox(0, -8, 0, 0, 16, 9), PartPose.offset(0, 0, 7));
		body.addOrReplaceChild("back_fin", CubeListBuilder.create().texOffs(98, 0).addBox(0, -6, 0, 0, 6, 12), PartPose.offset(0, -7, -2));
		body.addOrReplaceChild("right_fin", CubeListBuilder.create().texOffs(84, 20).addBox(-8, 0, -4, 8, 0, 8), PartPose.offset(-7, 2, 2));
		body.addOrReplaceChild("left_fin", CubeListBuilder.create().texOffs(84, 20).mirror().addBox(0, 0, -4, 8, 0, 8), PartPose.offset(7, 2, 2));
		PartDefinition stalk = head.addOrReplaceChild("stalk", CubeListBuilder.create().texOffs(64, 44).addBox(-0.5F, -11, -0.5F, 1, 11, 1), PartPose.offset(0, -7, -3));
		PartDefinition line = stalk.addOrReplaceChild("line", CubeListBuilder.create().texOffs(70, 44).addBox(-0.5F, -0.5F, -9, 1, 1, 9), PartPose.offset(0, -10.5F, 0));
		line.addOrReplaceChild("lure", CubeListBuilder.create().texOffs(92, 44).addBox(-2.5F, -1, -2.5F, 5, 5, 5), PartPose.offset(0, 0, -9));
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public ModelPart root() {
		return this.root;
	}

	@Override
	public void setupAnim(Lanternjaw jaw, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
		boolean striking = jaw.mood() == Lanternjaw.Mood.STRIKING || jaw.mood() == Lanternjaw.Mood.SLIPPING_AWAY;
		float gape = jaw.gape(age - jaw.tickCount);
		float beat = striking ? 1.1F : 0.16F;
		float swing = striking ? 0.5F : 0.22F;
		this.tail.yRot = swing * Mth.sin(age * beat);
		this.tailFin.yRot = swing * 1.4F * Mth.sin(age * beat - 0.9F);
		this.rightFin.zRot = -0.35F - 0.2F * Mth.sin(age * 0.12F);
		this.leftFin.zRot = -this.rightFin.zRot;
		this.jaw.xRot = 0.12F + gape * 0.85F;
		this.head.xRot = -gape * 0.35F;
		// The lure sways on its own, and hangs level whatever the head does.
		this.stalk.xRot = 0.45F + 0.08F * Mth.sin(age * 0.07F);
		this.stalk.zRot = 0.1F * Mth.sin(age * 0.05F);
		this.line.xRot = 0.15F + 0.1F * Mth.sin(age * 0.07F + 1);
		this.lure.xRot = -this.stalk.xRot - this.line.xRot - this.head.xRot;
	}
}
