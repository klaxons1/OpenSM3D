package code;

import java.io.DataInputStream;
import java.io.IOException;

/** Primitive-array Z1 geometry decoder. No M3G objects or boxed corners. */
final class Z1Geometry {
    final short[] positions;
    final short[] normals;
    final short[] texCoords;
    final int[][] indices;
    final int[][] stripLengths;
    final float uvScale;

    private Z1Geometry(short[] p, short[] n, short[] uv, int[][] i, int[][] lengths, float scale) {
        positions = p;
        normals = n;
        texCoords = uv;
        indices = i;
        stripLengths = lengths;
        uvScale = scale;
    }

    static Z1Geometry read(DataInputStream input, int submeshes) throws IOException {
        if(submeshes < 1 || submeshes > 255) throw new IOException("Invalid Z1 submesh count");
        short[] sourcePositions = readVectors(input, 3);
        short[] sourceNormals = readVectors(input, 3);
        int uOffset = input.readInt();
        int vOffset = input.readInt();
        int scale = input.readInt();
        short[] sourceUV = new short[input.readUnsignedShort() * 2];
        for (int i = 0; i < sourceUV.length; i += 2) {
            sourceUV[i] = (short) (input.readUnsignedByte() + uOffset);
            sourceUV[i + 1] = (short) (input.readUnsignedByte() + vOffset);
        }
        return readCorners(input, submeshes, sourcePositions, sourceNormals, sourceUV, scale / 1000000f);
    }

    private static short[] readVectors(DataInputStream input, int components) throws IOException {
        short[] values = new short[input.readUnsignedShort() * components];
        for (int i = 0; i < values.length; i++) values[i] = input.readByte();
        return values;
    }

    private static Z1Geometry readCorners(DataInputStream input, int submeshes,
            short[] sourcePositions, short[] sourceNormals, short[] sourceUV, float scale) throws IOException {
        int triangles = input.readUnsignedShort();
        int corners = triangles * 3;
        byte[] materials = new byte[triangles];
        int[] counts = new int[submeshes];
        for (int i = 0; i < triangles; i++) {
            int material = input.readUnsignedByte();
            if (material >= submeshes || input.readUnsignedByte() != 3) {
                throw new IOException("Invalid Z1 triangle");
            }
            materials[i] = (byte) material;
            counts[material] += 3;
        }
        int[] positionIds = new int[corners];
        int[] normalIds = new int[corners];
        for (int i = 0; i < corners; i++) positionIds[i] = input.readUnsignedShort();
        for (int i = 0; i < corners; i++) normalIds[i] = input.readUnsignedShort();
        short[] positions = new short[corners * 3];
        short[] normals = new short[corners * 3];
        short[] uv = new short[corners * 2];
        int tableSize = 1;
        while (tableSize < corners * 2) tableSize <<= 1;
        int[] table = new int[tableSize];
        int[] remapped = new int[corners];
        int vertices = 0;
        for (int i = 0; i < corners; i++) {
            int p = positionIds[i] * 3;
            int n = normalIds[i] * 3;
            int t = input.readUnsignedShort() * 2;
            if (p + 2 >= sourcePositions.length || n + 2 >= sourceNormals.length || t + 1 >= sourceUV.length) {
                throw new IOException("Invalid Z1 vertex index");
            }
            int hash = 1;
            for (int c = 0; c < 3; c++) hash = hash * 31 + sourcePositions[p + c];
            for (int c = 0; c < 3; c++) hash = hash * 31 + sourceNormals[n + c];
            hash = (hash * 31 + sourceUV[t]) * 31 + sourceUV[t + 1];
            int slot = (hash ^ (hash >>> 16)) & (tableSize - 1);
            int vertex;
            while (true) {
                vertex = table[slot] - 1;
                if (vertex == -1) {
                    if (vertices >= 65535) throw new IOException("Too many Z1 vertices");
                    vertex = vertices++;
                    table[slot] = vertex + 1;
                    for (int c = 0; c < 3; c++) {
                        positions[vertex * 3 + c] = sourcePositions[p + c];
                        normals[vertex * 3 + c] = sourceNormals[n + c];
                    }
                    uv[vertex * 2] = sourceUV[t];
                    uv[vertex * 2 + 1] = sourceUV[t + 1];
                    break;
                }
                if (sameVertex(vertex, positions, normals, uv, sourcePositions, p, sourceNormals, n, sourceUV, t)) break;
                slot = (slot + 1) & (tableSize - 1);
            }
            remapped[i] = vertex;
        }
        int[][] indices = new int[submeshes][];
        int[][] lengths = new int[submeshes][];
        for (int material = 0; material < submeshes; material++) {
            if (counts[material] == 0) throw new IOException("Empty Z1 submesh");
            int[] trianglesInOrder = new int[counts[material]];
            int cursor = 0;
            for (int i = 0; i < triangles; i++) {
                if ((materials[i] & 255) == material) {
                    System.arraycopy(remapped, i * 3, trianglesInOrder, cursor, 3);
                    cursor += 3;
                }
            }
            buildStrips(trianglesInOrder, indices, lengths, material);
        }
        return new Z1Geometry(trim(positions, vertices * 3), trim(normals, vertices * 3),
                trim(uv, vertices * 2), indices, lengths, scale);
    }

    private static boolean sameVertex(int vertex, short[] p, short[] n, short[] uv,
            short[] sourceP, int pi, short[] sourceN, int ni, short[] sourceUV, int ti) {
        for (int c = 0; c < 3; c++) {
            if (p[vertex * 3 + c] != sourceP[pi + c] || n[vertex * 3 + c] != sourceN[ni + c]) return false;
        }
        return uv[vertex * 2] == sourceUV[ti] && uv[vertex * 2 + 1] == sourceUV[ti + 1];
    }

    private static short[] trim(short[] source, int length) {
        short[] result = new short[length];
        System.arraycopy(source, 0, result, 0, length);
        return result;
    }

    // Only join consecutive triangles. Preserve material, triangle order, and winding.
    private static void buildStrips(int[] triangles, int[][] indices, int[][] lengths, int material) {
        int[] output = new int[triangles.length];
        int[] strips = new int[triangles.length / 3];
        int written = 0;
        int stripCount = 0;
        for (int first = 0; first < triangles.length;) {
            int bestRotation = 0;
            int bestLength = 3;
            for (int rotation = 0; rotation < 3; rotation++) {
                int previous = triangles[first + (rotation + 1) % 3];
                int last = triangles[first + (rotation + 2) % 3];
                int length = 3;
                for (int next = first + 3; next < triangles.length; next += 3) {
                    int third = nextCorner(triangles, next, previous, last, length);
                    if (third < 0) break;
                    previous = last;
                    last = third;
                    length++;
                }
                if (length > bestLength) {
                    bestLength = length;
                    bestRotation = rotation;
                }
            }
            for (int c = 0; c < 3; c++) output[written++] = triangles[first + (bestRotation + c) % 3];
            for (int length = 3; length < bestLength; length++) {
                output[written] = nextCorner(triangles, first + 3 * (length - 2),
                        output[written - 2], output[written - 1], length);
                written++;
            }
            strips[stripCount++] = bestLength;
            first += 3 * (bestLength - 2);
        }
        indices[material] = new int[written];
        System.arraycopy(output, 0, indices[material], 0, written);
        lengths[material] = new int[stripCount];
        System.arraycopy(strips, 0, lengths[material], 0, stripCount);
    }

    private static int nextCorner(int[] triangles, int start, int previous, int last, int length) {
        int a = (length & 1) == 0 ? previous : last;
        int b = (length & 1) == 0 ? last : previous;
        for (int c = 0; c < 3; c++) {
            if (triangles[start + c] == a && triangles[start + (c + 1) % 3] == b) {
                return triangles[start + (c + 2) % 3];
            }
        }
        return -1;
    }
}
