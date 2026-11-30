package code;


import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.microedition.lcdui.Image;
import javax.microedition.m3g.*;

public final class ResourceLoader {

    public static int texturesCount = 0;
    public static Texture2D[] textures;
    private static String[] texturesNames;
    public static boolean[] texturesUsedTwice;

    public static void clearTextures() {
        int retained = 0;
        for(int i = 0; i < texturesCount; ++i) {
            if(texturesUsedTwice[i]) {
                textures[retained] = textures[i];
                texturesNames[retained] = texturesNames[i];
                texturesUsedTwice[retained] = true;
                retained++;
            }
        }
        for(int i = retained; i < texturesCount; ++i) {
            textures[i] = null;
            texturesNames[i] = null;
            texturesUsedTwice[i] = false;
        }
        texturesCount = retained;
        System.gc();
    }

    public static void initTexturesMassive() {
        texturesCount = 0;
        textures = new Texture2D[100];
        texturesNames = new String[100];
        texturesUsedTwice = new boolean[100];
        System.gc();
    }

    private static int findTextureId(String path) {
        for(int i = 0; i < texturesCount; i++) {
            if(path.equals(texturesNames[i]) && !path.equals("")) {
                return i;
            }
        }

        return -1;
    }

    public static Mesh loadZ1Model(String path) throws IOException {
        InputStream input = Main.main.getClass().getResourceAsStream("/gamedata/meshes" + path);
        if(input == null) throw new IOException("Missing Z1 model: " + path);
        DataInputStream dis = new DataInputStream(input);

        try {
            dis.readLong();
            dis.readLong();

            int submeshesCount = dis.readUnsignedByte();
            if(submeshesCount == 0) throw new IOException("Empty Z1 model: " + path);
            String[] submeshTexture = new String[submeshesCount];
            float[] submeshAlphaTest = new float[submeshesCount];
            byte[] submeshBlendingMode = new byte[submeshesCount];
            byte[] submeshDoublesided = new byte[submeshesCount];

            for(int i = 0; i < submeshTexture.length; ++i) {
                char[] texNameChars = new char[dis.readUnsignedByte()];

                for(int i2 = 0; i2 < texNameChars.length; ++i2) {
                    texNameChars[i2] = (char) dis.readByte();
                }

                submeshTexture[i] = String.valueOf(texNameChars);
                submeshAlphaTest[i] = dis.readByte();
                submeshBlendingMode[i] = dis.readByte();
                submeshDoublesided[i] = dis.readByte();
            }

            Z1Geometry geometry = Z1Geometry.read(dis, submeshesCount);
            int vertexCount = geometry.positions.length / 3;
            VertexArray vertexPositions = new VertexArray(vertexCount, 3, 2);
            vertexPositions.set(0, vertexCount, geometry.positions);
            VertexArray vertexNormals = new VertexArray(vertexCount, 3, 2);
            vertexNormals.set(0, vertexCount, geometry.normals);
            VertexArray vertexUVS = new VertexArray(vertexCount, 2, 2);
            vertexUVS.set(0, vertexCount, geometry.texCoords);
            VertexBuffer vb = new VertexBuffer();
            vb.setPositions(vertexPositions, 1, null);
            vb.setNormals(vertexNormals);
            vb.setTexCoords(0, vertexUVS, geometry.uvScale, null);

            IndexBuffer[] indexBufferMassive = new IndexBuffer[submeshesCount];
            Appearance[] appearanceMassive = new Appearance[submeshesCount];

            for(int sbMesh = 0; sbMesh < submeshesCount; sbMesh++) {
                appearanceMassive[sbMesh] = new Appearance();
                CompositingMode cm = new CompositingMode();
            cm.setAlphaWriteEnable(false);

                Material mat = new Material();
                appearanceMassive[sbMesh].setMaterial(mat);

                if(submeshAlphaTest[sbMesh] == 0.0F) {
                    mat.setColor(Material.EMISSIVE, 0xffffffff);
                /*} else if(submeshAlphaTest[sbMesh] < 0) {
                    //Glass material (??)
                    //From STALKER MOBILE HD
                    mat.setShininess(48);
                    mat.setColor(Material.SPECULAR, 0xffffffff);
                    mat.setColor(Material.DIFFUSE, 0xff888888);
                */} else {
                    cm.setAlphaThreshold(submeshAlphaTest[sbMesh] / 100.0F);
                }

                if(submeshBlendingMode[sbMesh] != 0) {
                    cm.setBlending(submeshBlendingMode[sbMesh]);
                }

                appearanceMassive[sbMesh].setCompositingMode(cm);
                indexBufferMassive[sbMesh] = new TriangleStripArray(geometry.indices[sbMesh], geometry.stripLengths[sbMesh]);
            }

            Mesh mesh = new Mesh(vb, indexBufferMassive, appearanceMassive);

            try {
                for(int i = 0; i < submeshesCount; ++i) {
                    String textureName;
                    if((textureName = submeshTexture[i]).length() != 0) {
                        Texture2D texture = getTexture(textureName);
                        mesh.getAppearance(i).setTexture(0, texture);
                        // Z1 has no vertex colors or node alpha animation. RGB textures are opaque.
                        // Keep the material unchanged: threshold zero in the file also means emissive.
                        if(texture != null && texture.getImage().getFormat() == Image2D.RGB) {
                            mesh.getAppearance(i).getCompositingMode().setAlphaThreshold(0);
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            PolygonMode[] polygonModes = new PolygonMode[2];
            for(int i = 0; i < submeshesCount; ++i) {
                int mode = submeshDoublesided[i] == 1 ? 1 : 0;
                if(polygonModes[mode] == null) {
                    PolygonMode pm = new PolygonMode();
                    pm.setPerspectiveCorrectionEnable(true);
                    pm.setCulling(mode == 1 ? PolygonMode.CULL_NONE : PolygonMode.CULL_BACK);
                    pm.setTwoSidedLightingEnable(mode == 1);
                    polygonModes[mode] = pm;
                }
                mesh.getAppearance(i).setPolygonMode(polygonModes[mode]);
            }

            mesh.setScale(0.1F, 0.1F, 0.1F);

            ModChanges.updateZ1Models(mesh, path);

            return mesh;
        } finally {
            dis.close();
        }
    }

    private static void cacheTexture(String path, Texture2D texture) {
        if(texturesCount < textures.length) {
            texturesNames[texturesCount] = path;
            textures[texturesCount] = texture;
            texturesUsedTwice[texturesCount] = false;
            texturesCount++;
        }
    }

    static Image2D createTextureImage(Image image) {
        int width = image.getWidth();
        int[] row = new int[width];
        for(int y = 0; y < image.getHeight(); y++) {
            image.getRGB(row, 0, width, 0, y, width, 1);
            if(!isOpaqueRow(row)) return new Image2D(Image2D.RGBA, image);
        }
        return new Image2D(Image2D.RGB, image);
    }

    static boolean isOpaqueRow(int[] pixels) {
        for(int i = 0; i < pixels.length; i++) {
            if((pixels[i] >>> 24) != 255) return false;
        }
        return true;
    }

    public static Texture2D getTexture(String path) {
        Texture2D tex = null;

        try {
            int textureId = findTextureId(path);
            
            if(textureId != -1) {
                tex = textures[textureId];
                texturesUsedTwice[textureId] = true;
            } else {
                String textureAdress = "/gamedata/textures/" + path;

                Image2D img2d;
                if(path.indexOf("texobj") != -1) {
                    img2d = ModChanges.loadIndexedImage(textureAdress);
                } else {
                    Image img = Image.createImage(textureAdress);
                    //Todo не использовать RGBA, когда возможно
                    img2d = createTextureImage(img);
                }
                
                tex = new Texture2D(img2d);
                
                cacheTexture(path, tex);
            }

            tex.setBlending(Texture2D.FUNC_MODULATE);
            tex.setBlendColor(0x000000);
            tex.setFiltering(Texture2D.FILTER_BASE_LEVEL, Texture2D.FILTER_NEAREST);
            
        } catch (Exception e) {
            e.printStackTrace();
        }

        return tex;
    }

    public static Sprite3D getSprite(int spriteId) {
        Image img;
        Image2D img2D = null;
        Texture2D tex = null;
        String path = spriteId > -100 ? GameScene.objectTextureName[spriteId] : "blood.png";
        if(spriteId == -101) path = ""; // -101 is weapon fire
        
        int textureId = findTextureId(path);

        try {
            if(textureId != -1) {
                tex = textures[textureId];
                
                img2D = tex.getImage();
                texturesUsedTwice[textureId] = true;
            } else if(spriteId == -101) {
                img = PlayerHUD.weaponFireImage;
                
                img2D = new Image2D(Image2D.RGBA, img);
                tex = new Texture2D(img2D);
            } else {
                img = Image.createImage("/gamedata/textures/" + path);
                img2D = new Image2D(Image2D.RGBA, img);
                tex = new Texture2D(img2D);
                
                cacheTexture(path, tex);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        CompositingMode cm = new CompositingMode();
        if(spriteId == -100) {
            cm.setBlending(CompositingMode.ALPHA);
        } else if(spriteId == -101) {
            cm.setBlending(CompositingMode.ALPHA_ADD);
        } else {
            cm.setBlending(GameScene.objectSpriteBlendMode[spriteId]);
        }

        if(spriteId != -101) {
            cm.setAlphaThreshold(1.0F);
        } else {
            cm.setAlphaThreshold(0.6F);
        }

        Appearance ap = new Appearance();
        ap.setCompositingMode(cm);
        ap.setTexture(0, tex);
        ap.setLayer(63); //render sprites after all geometry
		
		//Set alpha threshold instead of alpha test
		if(path.indexOf("tree") != -1) {
			cm.setAlphaWriteEnable(false);
			cm.setBlending(CompositingMode.REPLACE);
			cm.setAlphaThreshold(0.5f);
			ap.setLayer(1); //render after geometry
			//probably z write can be disabled?
		}

        Sprite3D spr = new Sprite3D(true, img2D, ap);
        //STALKER MOBILE HD
        //if(path.indexOf("glare") > -1) spr.scale(1.3f, 1.3f, 1.3f);

        return spr;
    }
}
