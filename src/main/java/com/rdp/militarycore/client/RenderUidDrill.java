package com.rdp.militarycore.client;

import com.rdp.militarycore.warfare.uid.EntityUidDrill;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.*;

/** Small metallic burrower with a rotating conical bit and a flashing armed body. */
@SideOnly(Side.CLIENT)
public final class RenderUidDrill extends Render<EntityUidDrill> {
    public RenderUidDrill(RenderManager manager) { super(manager); shadowSize = .25f; }
    @Override protected ResourceLocation getEntityTexture(EntityUidDrill entity) { return net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE; }
    @Override public void doRender(EntityUidDrill entity, double x, double y, double z, float yaw, float partial) {
        GlStateManager.pushMatrix(); GlStateManager.translate(x, y + .25, z);
        double dx = entity.posX - entity.lastTickPosX, dz = entity.posZ - entity.lastTickPosZ;
        if (dx * dx + dz * dz > .00001) GlStateManager.rotate((float)-Math.toDegrees(Math.atan2(dz, dx)), 0, 1, 0);
        GlStateManager.disableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull();
        boolean flash = entity.fuse() >= 0 && (entity.ticksExisted / 4) % 2 == 0;
        BufferBuilder b = Tessellator.getInstance().getBuffer(); b.begin(7, DefaultVertexFormats.POSITION_COLOR);
        float r = flash ? 1 : .35f, g = flash ? .12f : .4f, blue = flash ? .06f : .43f;
        face(b, -.3, -.18, -.18, .2, -.18, -.18, .2, .18, -.18, -.3, .18, -.18, r, g, blue);
        face(b, -.3, -.18, .18, -.3, .18, .18, .2, .18, .18, .2, -.18, .18, r, g, blue);
        face(b, -.3, .18, -.18, .2, .18, -.18, .2, .18, .18, -.3, .18, .18, r, g, blue);
        face(b, -.3, -.18, -.18, -.3, -.18, .18, .2, -.18, .18, .2, -.18, -.18, r, g, blue);
        face(b, -.3, -.18, -.18, -.3, .18, -.18, -.3, .18, .18, -.3, -.18, .18, r, g, blue);
        face(b, .2, -.18, -.18, .2, -.18, .18, .2, .18, .18, .2, .18, -.18, r, g, blue);
        Tessellator.getInstance().draw();
        GlStateManager.rotate((entity.ticksExisted + partial) * 20, 1, 0, 0);
        b.begin(4, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, c = (i + 1) * Math.PI / 6; float shade = i % 2 == 0 ? .85f : .55f;
            vertex(b, .55, 0, 0, 1, 1, 1); vertex(b, .2, Math.cos(a) * .22, Math.sin(a) * .22, shade, shade, shade);
            vertex(b, .2, Math.cos(c) * .22, Math.sin(c) * .22, shade, shade, shade);
        }
        Tessellator.getInstance().draw();
        GlStateManager.enableCull(); GlStateManager.enableLighting(); GlStateManager.enableTexture2D(); GlStateManager.color(1, 1, 1, 1); GlStateManager.popMatrix();
        super.doRender(entity, x, y, z, yaw, partial);
    }
    private static void vertex(BufferBuilder b, double x, double y, double z, float r, float g, float blue) { b.pos(x, y, z).color(r, g, blue, 1).endVertex(); }
    private static void face(BufferBuilder b, double x1, double y1, double z1, double x2, double y2, double z2,
            double x3, double y3, double z3, double x4, double y4, double z4, float r, float g, float blue) {
        vertex(b, x1, y1, z1, r, g, blue); vertex(b, x2, y2, z2, r, g, blue);
        vertex(b, x3, y3, z3, r, g, blue); vertex(b, x4, y4, z4, r, g, blue);
    }
}
