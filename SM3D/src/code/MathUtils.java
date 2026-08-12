package code;

import java.io.DataInputStream;
import java.util.Random;

public final class MathUtils {

    private static final Random random = new Random(System.currentTimeMillis());
    public static int framesCount = 0;
    public static long previousTime = System.currentTimeMillis();
    public static int fps = 30;

    public static final int getRandomNumber(int max) //Случайное число в пределах [0, max)
    {
        return (random.nextInt() & Integer.MAX_VALUE) % max;
    }

    //Градусы в одном радиане, чтобы не делить на Math.PI в рантайме
    private static final float RAD_TO_DEG = 57.295776F; // 180 / PI
    private static final float PI_F = 3.1415927F;

    //https://developer.download.nvidia.com/cg/acos.html
    //Считаем во float: на CLDC-устройствах double-арифметика заметно медленнее,
    //а точности float здесь с запасом (результат всё равно приводится к float)
    public static float acos(float x) {
        boolean negate = x < 0.0F;

        if(negate) x = -x;
        //Защита от NaN при накоплении погрешности во входном косинусе
        if(x > 1.0F) x = 1.0F;

        float ret = -0.0187293F;
        ret = ret * x;
        ret = ret + 0.0742610F;
        ret = ret * x;
        ret = ret - 0.2121144F;
        ret = ret * x;
        ret = ret + 1.5707288F;
        ret = ret * (float) Math.sqrt(1.0F - x);

        if(negate) ret = PI_F - ret;

        return ret * RAD_TO_DEG;
    }

    public static float distance2D(float x1, float y1, float x2, float y2) {
        return (float) Math.sqrt(distance2DSquared(x1, y1, x2, y2));
    }

    //Квадрат расстояния: без sqrt. Годится для сравнений и теоремы косинусов
    public static float distance2DSquared(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        return dx * dx + dy * dy;
    }

    public static float distance3D(float x1, float y1, float z1, float x2, float y2, float z2) {
        return (float) Math.sqrt(distance3DSquared(x1, y1, z1, x2, y2, z2));
    }

    public static float distance3DSquared(float x1, float y1, float z1, float x2, float y2, float z2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        return dx * dx + dy * dy + dz * dz;
    }

    public static final int isPositiveOrNegative(int x) //Число больше нуля?
    {
        return x > 0 ? 1 : (x < 0 ? -1 : 0); //1 если больше. -1 если меньше. 0 если равно нулю ^^
    }

    public static final int calcFps() {
        //Кадр считаем всегда, иначе один кадр из каждого замера терялся
        framesCount++;

        long time = System.currentTimeMillis();
        long measureTime = time - previousTime;

        if(measureTime >= 1000L) {
            //Кадров в секунду = кадры * 1000 / прошедшее время (мс)
            fps = Math.max(1, (int) ((long) framesCount * 1000L / measureTime));

            framesCount = 0;
            previousTime = time;
        }

        return fps;
    }

    public static final DataInputStream getFileStream(String file) //Загрузить в память конкретный объект
    {
        return new DataInputStream(Main.main.getClass().getResourceAsStream(file));
    }

    public static short[] removeItemFromList(short[] items, int index) {
        short[] newItems;
        
        if(index == items.length - 1) //Если предмет в конце списка
        {
            newItems = new short[index];
            System.arraycopy(items, 0, newItems, 0, index);
        } else {
            //todo можно упростить ?
            for(int i = index; i < items.length - 1; i++) {
                items[i] = items[i + 1];
                items[i + 1] = -1;
            }

            int newLength = 0;
            for(int i = 0; i < items.length; i++) {
                if(items[i] == -1) {
                    newLength = i;
                    break;
                }
            }

            newItems = new short[newLength];
            System.arraycopy(items, 0, newItems, 0, newLength);
        }

        return newItems;
    }
    
    public static int clamp(int value, int min, int max)
    {
        //Раньше результат Math.min/Math.max выбрасывался и возвращался
        //исходный value - метод не делал ничего
        return Math.min(Math.max(value, min), max);
    }
}
