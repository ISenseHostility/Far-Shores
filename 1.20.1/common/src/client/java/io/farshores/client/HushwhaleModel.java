package io.farshores.client;

import io.farshores.FarShores;
import io.farshores.storm.Hushwhale;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Drawn at two and a quarter times this size. The places on the texture are matched by tools/make_textures.py. */
final class HushwhaleModel extends HierarchicalModel<Hushwhale> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(FarShores.id("hushwhale"), "main");

	private final ModelPart root;
	private final ModelPart body;
	private final ModelPart jaw;
	private final ModelPart rump;
	private final ModelPart tail;
	private final ModelPart flukes;
	private final ModelPart rightFin;
	private final ModelPart leftFin;

	HushwhaleModel(ModelPart root) {
		this.root = root;
		this.body = root.getChild("body");
		this.jaw = this.body.getChild("head").getChild("jaw");
		this.rump = this.body.getChild("rump");
		this.tail = this.rump.getChild("tail");
		this.flukes = this.tail.getChild("flukes");
		this.rightFin = this.body.getChild("right_fin");
		this.leftFin = this.body.getChild("left_fin");
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-12, -9, -14, 24, 18, 28), PartPose.offset(0, 14, 0));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 46).addBox(-11, -8, -25, 22, 11, 25), PartPose.offset(0, 0, -13));
		head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 82).addBox(-10.5F, 0, -24, 21, 6, 25), PartPose.offset(0, 2.5F, 0));
		PartDefinition rump = body.addOrReplaceChild("rump", CubeListBuilder.create().texOffs(104, 0).addBox(-9, -7, 0, 18, 13, 20), PartPose.offset(0, -1, 13));
		rump.addOrReplaceChild("ridge", CubeListBuilder.create().texOffs(180, 0).addBox(-1, -2, 0, 2, 4, 9), PartPose.offset(0, -7, 3));
		PartDefinition tail = rump.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(104, 34).addBox(-5, -4, 0, 10, 7, 17), PartPose.offset(0, -1, 19));
		tail.addOrReplaceChild("flukes", CubeListBuilder.create().texOffs(104, 60).addBox(-17, -1, 0, 34, 2, 11), PartPose.offset(0, -0.5F, 15));
		body.addOrReplaceChild("right_fin", CubeListBuilder.create().texOffs(104, 76).addBox(-20, -1, -5, 20, 2, 10), PartPose.offset(-11, 6, -8));
		body.addOrReplaceChild("left_fin", CubeListBuilder.create().texOffs(104, 76).mirror().addBox(0, -1, -5, 20, 2, 10), PartPose.offset(11, 6, -8));
		return LayerDefinition.create(mesh, 256, 128);
	}

	@Override
	public ModelPart root() {
		return this.root;
	}

	@Override
	public void setupAnim(Hushwhale whale, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
		float beat = age * 0.045F;
		float effort = whale.isResting() ? 0.35F : 1;
		this.body.xRot = headPitch * Mth.DEG_TO_RAD - 0.03F * effort * Mth.sin(beat);
		this.rump.xRot = 0.1F * effort * Mth.sin(beat - 0.6F);
		this.tail.xRot = 0.17F * effort * Mth.sin(beat - 1.3F);
		this.flukes.xRot = 0.28F * effort * Mth.sin(beat - 2.1F);
		this.rightFin.zRot = -0.45F + 0.16F * effort * Mth.sin(beat * 0.8F);
		this.leftFin.zRot = -this.rightFin.zRot;
		this.rightFin.yRot = 0.35F;
		this.leftFin.yRot = -0.35F;
		// Breathing.
		this.jaw.xRot = 0.03F + 0.03F * Mth.sin(age * 0.03F);
	}
}
