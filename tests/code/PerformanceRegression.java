package code;

import java.io.*;
import java.lang.reflect.Method;
import java.util.*;
import javax.microedition.m3g.*;

/** Desktop logic tests only. API stubs do not validate rendering or phone timing. */
public final class PerformanceRegression {
    private static File root;
    private static final Map opacity = new HashMap();
    private static int assertions;
    private static int vertices;
    private static int indices;
    private static int joinedIndices;
    private static int strips;
    private static int triangles;
    private static int alphaTestsRemoved;

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }

    private static int header(DataInputStream in) throws Exception {
        in.readLong(); in.readLong();
        int materials = in.readUnsignedByte();
        for (int i = 0; i < materials; i++) {
            int length = in.readUnsignedByte();
            byte[] name = new byte[length];
            in.readFully(name);
            int alpha = in.readByte();
            in.readByte(); in.readByte();
            String texture = new String(name, "US-ASCII");
            if(alpha > 0 && opaqueTexture(texture)) alphaTestsRemoved++;
        }
        return materials;
    }

    private static boolean opaqueTexture(String texture) throws Exception {
        if(texture.length()==0) return false;
        if(opacity.containsKey(texture)) return ((Boolean)opacity.get(texture)).booleanValue();
        boolean opaque=true;
        File base=new File(root,"SM3D/res/gamedata/textures/"+texture);
        if(texture.indexOf("texobj")!=-1) {
            base=new File(base.getPath().substring(0,base.getPath().length()-3)+"data");
            DataInputStream data=new DataInputStream(new FileInputStream(base));
            DataInputStream palette=new DataInputStream(new FileInputStream(base+".pal"));
            try { opaque=new IndexedTexture(data,palette).opaque; }
            finally { data.close(); palette.close(); }
        } else {
            java.awt.image.BufferedImage image=javax.imageio.ImageIO.read(base);
            for(int y=0; y<image.getHeight(); y++) for(int x=0; x<image.getWidth(); x++) {
                if((image.getRGB(x,y)>>>24)!=255) opaque=false;
            }
        }
        opacity.put(texture,Boolean.valueOf(opaque));
        return opaque;
    }

    private static short[] vectors(DataInputStream in, int components, boolean signed) throws IOException {
        short[] result = new short[in.readUnsignedShort() * components];
        for(int i = 0; i < result.length; i++) result[i] = (short) (signed ? in.readByte() : in.readUnsignedByte());
        return result;
    }

    private static String attribute(short[] p, short[] n, short[] uv, int pi, int ni, int ti) {
        return p[pi*3]+","+p[pi*3+1]+","+p[pi*3+2]+"/"+
                n[ni*3]+","+n[ni*3+1]+","+n[ni*3+2]+"/"+uv[ti*2]+","+uv[ti*2+1];
    }

    private static String triangle(String a, String b, String c) {
        String first = a+";"+b+";"+c;
        String second = b+";"+c+";"+a;
        String third = c+";"+a+";"+b;
        return first.compareTo(second) < 0 ? (first.compareTo(third) < 0 ? first : third)
                : (second.compareTo(third) < 0 ? second : third);
    }

    private static Z1Geometry verify(byte[] bytes, String name) throws Exception {
        DataInputStream source = new DataInputStream(new ByteArrayInputStream(bytes));
        int materials = header(source);
        byte[] geometryBytes = new byte[source.available()];
        source.readFully(geometryBytes);
        Z1Geometry result = Z1Geometry.read(new DataInputStream(new ByteArrayInputStream(geometryBytes)), materials);
        DataInputStream original = new DataInputStream(new ByteArrayInputStream(geometryBytes));
        short[] p = vectors(original, 3, true);
        short[] n = vectors(original, 3, true);
        int uOffset = original.readInt(), vOffset = original.readInt(), scale = original.readInt();
        short[] uv = vectors(original, 2, false);
        for(int i=0; i<uv.length; i+=2) { uv[i] = (short)(uv[i]+uOffset); uv[i+1] = (short)(uv[i+1]+vOffset); }
        int count = original.readUnsignedShort();
        int[] materialIds = new int[count];
        for(int i=0; i<count; i++) { materialIds[i]=original.readUnsignedByte(); check(original.readUnsignedByte()==3, "source strip"); }
        int[] pi=new int[count*3], ni=new int[count*3], ti=new int[count*3];
        for(int i=0; i<pi.length; i++) pi[i]=original.readUnsignedShort();
        for(int i=0; i<ni.length; i++) ni[i]=original.readUnsignedShort();
        for(int i=0; i<ti.length; i++) ti[i]=original.readUnsignedShort();
        check(original.available()==0, name+": complete input");
        check(result.uvScale==scale/1000000f, name+": UV scale");
        Set unique = new HashSet();
        List[] expected = new List[materials];
        for(int i=0; i<materials; i++) expected[i]=new ArrayList();
        for(int i=0; i<count; i++) {
            String[] corners = new String[3];
            for(int c=0; c<3; c++) { int j=i*3+c; corners[c]=attribute(p,n,uv,pi[j],ni[j],ti[j]); unique.add(corners[c]); }
            expected[materialIds[i]].add(triangle(corners[0],corners[1],corners[2]));
        }
        check(unique.size()==result.positions.length/3, name+": exact attribute deduplication");
        Set actualUnique = new HashSet();
        for(int i=0; i<result.positions.length/3; i++) actualUnique.add(attribute(result.positions,result.normals,result.texCoords,i,i,i));
        check(unique.equals(actualUnique), name+": every attribute preserved");
        int joined=0;
        for(int m=0; m<materials; m++) {
            List actual = new ArrayList();
            int cursor=0;
            int[] output=result.indices[m];
            for(int s=0; s<result.stripLengths[m].length; s++) {
                int length=result.stripLengths[m][s];
                check(length>=3, name+": valid strip length");
                if(s>0) joined+=(joined&1)==0?2:3;
                joined+=length;
                for(int j=0; j<length-2; j++) {
                    int a=output[cursor+j], b=output[cursor+j+1], c=output[cursor+j+2];
                    if((j&1)!=0) { int temp=a; a=b; b=temp; }
                    actual.add(triangle(attribute(result.positions,result.normals,result.texCoords,a,a,a),
                            attribute(result.positions,result.normals,result.texCoords,b,b,b),
                            attribute(result.positions,result.normals,result.texCoords,c,c,c)));
                }
                cursor+=length;
            }
            check(cursor==output.length, name+": index length");
            check(actual.equals(expected[m]), name+": ordered triangles, winding, seams, materials");
            indices+=output.length;
            strips+=result.stripLengths[m].length;
            // Native joining parity starts afresh for each submesh.
            joinedIndices+=joined;
            joined=0;
        }
        vertices+=result.positions.length/3;
        triangles+=count;
        return result;
    }

    private static byte[] synthetic(Random random, int count, boolean chain) throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(bytes);
        out.writeLong(0); out.writeLong(0); out.writeByte(1);
        out.writeByte(0); out.writeByte(100); out.writeByte(0); out.writeByte(0);
        int entries=chain?count+2:12;
        out.writeShort(entries);
        for(int i=0; i<entries; i++) { out.writeByte(i%127); out.writeByte(i/127); out.writeByte(0); }
        out.writeShort(2);
        out.write(new byte[]{0,127,0,0,0,127});
        out.writeInt(-32770); out.writeInt(32767); out.writeInt(125000);
        out.writeShort(3); out.write(new byte[]{0,0,64,127,(byte)255,(byte)255});
        out.writeShort(count);
        for(int i=0; i<count; i++) { out.writeByte(0); out.writeByte(3); }
        for(int i=0; i<count; i++) {
            if(chain) {
                out.writeShort((i&1)==0?i:i+1); out.writeShort((i&1)==0?i+1:i); out.writeShort(i+2);
            } else for(int c=0; c<3; c++) out.writeShort(random.nextInt(entries));
        }
        for(int i=0; i<count*3; i++) out.writeShort(chain?0:random.nextInt(2));
        for(int i=0; i<count*3; i++) out.writeShort(chain?0:random.nextInt(3));
        out.close(); return bytes.toByteArray();
    }

    private static void palettes(File root) throws Exception {
        for(int i=1; i<=2; i++) {
            File base=new File(root,"SM3D/res/gamedata/textures/texobj"+i+".data");
            DataInputStream data=new DataInputStream(new FileInputStream(base));
            DataInputStream palette=new DataInputStream(new FileInputStream(base+".pal"));
            try { IndexedTexture decoded=new IndexedTexture(data,palette); check(decoded.opaque,"packaged atlas is opaque"); check(decoded.palette.length==768,"RGB palette"); }
            finally { data.close(); palette.close(); }
        }
        byte[] colors=new byte[768]; colors[1]=(byte)255;
        IndexedTexture transparent=new IndexedTexture(new DataInputStream(new ByteArrayInputStream(new byte[]{0,0,0})),
                new DataInputStream(new ByteArrayInputStream(colors)));
        check(!transparent.opaque && transparent.palette[3]==0 && transparent.palette[7]==(byte)255,"transparent key preserved");
        IndexedTexture unused=new IndexedTexture(new DataInputStream(new ByteArrayInputStream(new byte[]{0,0,1})),
                new DataInputStream(new ByteArrayInputStream(colors)));
        check(unused.opaque,"unused transparent key needs no alpha");
        try { new IndexedTexture(new DataInputStream(new ByteArrayInputStream(new byte[]{1,1,0})),
                new DataInputStream(new ByteArrayInputStream(colors))); throw new AssertionError("truncation accepted"); }
        catch(EOFException expected) { assertions++; }
    }

    private static void rejectGeometry(byte[] bytes) throws Exception {
        try {
            Z1Geometry.read(new DataInputStream(new ByteArrayInputStream(bytes)),1);
            throw new AssertionError("Malformed geometry accepted");
        } catch(IOException expected) { assertions++; }
    }

    private static void malformedGeometry() throws Exception {
        byte[] bytes=synthetic(new Random(7),2,false);
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
        header(in);
        byte[] payload=new byte[in.available()]; in.readFully(payload);
        byte[] truncated=new byte[payload.length-1];
        System.arraycopy(payload,0,truncated,0,truncated.length);
        rejectGeometry(truncated);
        byte[] badIndex=(byte[])payload.clone();
        badIndex[badIndex.length-2]=(byte)255; badIndex[badIndex.length-1]=(byte)255;
        rejectGeometry(badIndex);
        DataInputStream shape=new DataInputStream(new ByteArrayInputStream(payload));
        vectors(shape,3,true); vectors(shape,3,true);
        shape.readInt(); shape.readInt(); shape.readInt(); vectors(shape,2,false); shape.readUnsignedShort();
        int faceOffset=payload.length-shape.available();
        byte[] badMaterial=(byte[])payload.clone(); badMaterial[faceOffset]=1;
        rejectGeometry(badMaterial);
        byte[] badStrip=(byte[])payload.clone(); badStrip[faceOffset+1]=4;
        rejectGeometry(badStrip);
    }

    private static void fps() {
        MathUtils.previousTime=0; MathUtils.framesCount=0;
        for(int i=1; i<=24; i++) MathUtils.calcFps(i*50L);
        check(MathUtils.fps==20,"20 FPS");
        MathUtils.previousTime=0; MathUtils.framesCount=9;
        check(MathUtils.calcFps(1200)==8,"divide by elapsed time; count reporting frame");
        MathUtils.previousTime=5000; MathUtils.framesCount=100;
        MathUtils.calcFps(4000);
        check(MathUtils.framesCount==1 && MathUtils.previousTime==4000,"clock rollback");
        MathUtils.resetFps();
        check(MathUtils.framesCount==0 && MathUtils.fps==30,"reset after menu or loading");
    }

    private static void textureCache() throws Exception {
        // Suite API stubs suffice for reference identity; not for rendering tests.
        ResourceLoader.initTexturesMassive();
        Method cache=ResourceLoader.class.getDeclaredMethod("cacheTexture",new Class[]{String.class,Texture2D.class});
        Method find=ResourceLoader.class.getDeclaredMethod("findTextureId",new Class[]{String.class});
        cache.setAccessible(true); find.setAccessible(true);
        Texture2D first=new Texture2D(new Image2D(Image2D.RGB,1,1,new byte[3]));
        Texture2D retained=new Texture2D(new Image2D(Image2D.RGB,1,1,new byte[3]));
        cache.invoke(null,new Object[]{"first",first}); cache.invoke(null,new Object[]{"retained",retained});
        ResourceLoader.texturesUsedTwice[1]=true;
        ResourceLoader.clearTextures();
        check(ResourceLoader.texturesCount==1 && ResourceLoader.textures[0]==retained,"retain and compact");
        cache.invoke(null,new Object[]{"new",first});
        check(ResourceLoader.textures[0]==retained,"new texture must not overwrite retained entry");
        check(((Integer)find.invoke(null,new Object[]{"retained"})).intValue()==0,"retained name follows entry");
        check(((Integer)find.invoke(null,new Object[]{"first"})).intValue()==-1,"discarded name cleared");
        for(int i=0; i<120; i++) cache.invoke(null,new Object[]{"extra"+i,first});
        check(ResourceLoader.texturesCount==100,"full cache does not overflow");
    }

    public static void main(String[] args) throws Exception {
        root=new File(args[0]);
        File[] files=new File(root,"SM3D/res/gamedata/meshes").listFiles();
        Arrays.sort(files);
        int meshes=0;
        for(int i=0; i<files.length; i++) if(files[i].getName().endsWith(".z1")) {
            DataInputStream input=new DataInputStream(new FileInputStream(files[i]));
            byte[] bytes=new byte[(int)files[i].length()]; input.readFully(bytes); input.close();
            verify(bytes,files[i].getName()); meshes++;
        }
        check(meshes==63 && triangles==2180 && vertices==3074,"packaged corpus totals");
        check(alphaTestsRemoved==74,"only fully opaque Z1 material textures lose alpha tests");
        System.out.println("Packaged Z1: meshes="+meshes+", triangles="+triangles+", vertices="+vertices+
                ", strips="+strips+", rawIndices="+indices+", nativeJoinedIndices="+joinedIndices+", opaqueAlphaTestsRemoved="+alphaTestsRemoved);
        Random random=new Random(12345);
        for(int i=0; i<200; i++) verify(synthetic(random,1+random.nextInt(100),false),"random "+i);
        for(int count=1; count<100; count++) {
            Z1Geometry chain=verify(synthetic(random,count,true),"chain "+count);
            check(chain.stripLengths[0].length==1 && chain.indices[0].length==count+2,"connected strip");
        }
        check(!opaqueTexture("texforest1.png"),"forest alpha preserved");
        palettes(root); malformedGeometry(); fps(); textureCache();
        check(ResourceLoader.isOpaqueRow(new int[]{0xff000000,0xffffffff}),"opaque RGB row");
        check(!ResourceLoader.isOpaqueRow(new int[]{0xff000000,0xfeffffff}),"partial alpha preserved");
        check(!ResourceLoader.isOpaqueRow(new int[]{0x00ffffff}),"transparent alpha preserved");
        System.out.println("PASS: "+assertions+" assertions. Logic/attribute tests only; no emulator or device run.");
    }
}
