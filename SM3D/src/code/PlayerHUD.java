package code;

import java.util.Vector;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

public final class PlayerHUD {

    //Резервируем всё под графику
    public static Graphics graphics = MasterCanvas.graphics;
    public static final int SCREEN_WIDTH = MainMenuScreen.scrWidth;
    public static final int SCREEN_HEIGHT = MainMenuScreen.scrHeight;

    //Переиспользуемый буфер под ResourceManager.getRectangleParamsInto,
    //чтобы не выделять int[4] на каждый вызов в цикле отрисовки.
    //Использовать только внутри одного метода отрисовки (однопоточный рендер)
    private static final int[] rectScratch = new int[4];

    //Цвета полосок HUD (раньше выбирались switch'ем внутри цикла)
    private static final int HEALTH_BAR_DARK = 9251614;   //Тёмно-красный
    private static final int HEALTH_BAR_LIGHT = 15704963; //Светло-красный
    private static final int ANTIRAD_BAR_DARK = 1594115;  //Тёмно-зелёный
    private static final int ANTIRAD_BAR_LIGHT = 2670136; //Светло-зелёный
    public static Image[] weaponHUDImages = new Image[4];
    public static Image[] crosshairImages = new Image[3];
    private static Image lockImage;
    private static Image damageImage;
    public static Image weaponFireImage;
    public static Image antiradHUDImage;
    public static boolean HUDImagesLoaded = false;
    
    //Координаты локаций на глобальной карте в ПДА
    public static int[] locCoord4;
    public static int[] locCoord5;
    public static int[] locCoord6;
    public static int[] locCoord7;
    public static int[] locCoord8;
    public static int[] locCoord9;
    public static int[] locCoord10;
    public static int[] locCoord11;
    public static int[] locCoord12;
    public static int[] locCoord13;
    public static int[] locCoord14;
    public static int[] locCoord15;
    public static int[] locCoord16;
    public static int[] locCoord17;
    public static int[] locCoord18;
    public static int[] locCoord19;
    public static int[] locCoord19second;
    public static int[][] locationsCoordinates;
    
    //Индикатор урона
    public static boolean playerDamaged;
    public static int timeToDisplayDamageIndicator;
    
    //Диалоги
    /**<pre>[номер фразы][номер линии][0] - начало строки
    *[номер фразы][номер линии][1] - конец строки</pre>*/
    private static Vector[] dialogLinesBreaks;
    /**Цвет, для которого была посчитана разбивка на строки в dialogLinesBreaks.
     * -1 = не посчитана. Позволяет не перебивать текст на строки каждый кадр*/
    private static byte[] dialogLinesBreaksColor;
    public static int offScreenAnswers;
    public static int yNPCReplicOffsetRelativeToWindow;
    public static int yNPCReplicOffset;
    private static int refTime;
    public static int npcPhrasesTimePassed;
    private static final int yPlayerAnswersStart;
    private static final int yAnswersWindowCapacity;
    private static int offsetFromPreviousAnswer;
    private static byte previousAnswer;
    private static boolean highlightCurrentAnswer;
    
    //Переход по карте
    public static boolean IsTransitActive;
    public static boolean IsTransitWasCompleted;
    public static int transitStartTime;
    public static byte previousLocation;
    //Макс ширина текстового поля с названием локации
    public static final int TEXT_TARGET_WIDTH;
    //Позиции букв для названия локации на карте
    public static Vector textLinesStartsEnds;
    //Позиции букв для костыля с названием "Лагерь" на карте
    private static Vector textLinesSpecialStartsEnds;
    //Растёт во время загрузки, сообщая об очистке памяти
    public static int garbageCollected;
    //Интро-текст
    public static boolean introRolledFully;
    private static Vector introTextLinesStartsEnds;
    private static int textTimeToRoll;
    private static int textRollsInterval;
    //Курсор-замок
    public static boolean doorLocked;
    //Деньги
    public static boolean showMoneyTaken;
    private static byte moneyTakenCount;
    
    /**Достаёт координаты точки локации на карте ПДА одним вызовом
     * вместо двух (раньше getRectangleParams вызывался дважды на точку
     * и каждый вызов создавал по два временных int[4])*/
    private static int[] getLocationCoord(int pointId) {
        ResourceManager.getRectangleParamsInto(41, pointId, 0, rectScratch);
        return new int[]{rectScratch[0], rectScratch[1]};
    }

    public static void loadLocationsCoordinates() {
        //x 209        y 289    Место крушения
        locCoord4 = getLocationCoord(4);
        //x 197        y 281    Лагерь (Первый)
        locCoord5 = getLocationCoord(5);
        //x 219        y 274    Найти артефакт на базе бандитов. Галош
        locCoord6 = getLocationCoord(6);
        //x 204        y 266    Убить бандитов на лесной дороге. Ржавый
        locCoord7 = getLocationCoord(7);
        //x 195        y 256    Найти сталкера в канализации. Ржавый
        locCoord8 = getLocationCoord(8);
        //x 206        y 244    Найти командира в логове бандитов. Командование
        locCoord9 = getLocationCoord(9);
        //x 206        y 222    Отправиться в лагерь сталкеров. Трусливый бандит
        locCoord10 = getLocationCoord(10);
        //x 186        y 230    Достать батарейку. Батька
        locCoord11 = getLocationCoord(11);
        //x 166        y 242    Разобраться с бандитами. Харя
        locCoord12 = getLocationCoord(12);
        //x 102        y 280    Без описания
        locCoord13 = getLocationCoord(13);
        //x 66        y 273     Ликвидировать учёного Маниковского. Кэп
        locCoord14 = getLocationCoord(14);
        //x 88        y 252     Прибыть в "точку выхода". Командование
        locCoord15 = getLocationCoord(15);
        //x 96        y 34      Найти ассистента учёного Кайназовского в убежище. Маниковский
        locCoord16 = getLocationCoord(16);
        //x 169        y 50     Разобраться с друзьями Беломора. Беломор
        locCoord17 = getLocationCoord(17);
        //x 114       y 80      Найти компакт-диск в канализации. Шланг
        locCoord18 = getLocationCoord(18);
        //x 26        y 108     Отправиться в убежище второй группы и разобраться со сложившейся ситуацией. Кайназовский
        locCoord19 = getLocationCoord(19);
        //x 26        y 108     Без описания
        locCoord19second = getLocationCoord(19);
        locationsCoordinates = new int[][]{locCoord4, locCoord5, locCoord6, 
            locCoord7, locCoord8, locCoord9, locCoord10, locCoord11, locCoord12, 
            locCoord13, locCoord14, locCoord15, locCoord16, locCoord17, 
            locCoord18, locCoord19, locCoord19second};
        //Число локаций совпадает с количеством локаций в игровых файлах.
        //Ниже неполный список локаций, которые мы посещаем.
        //0 - лесная тропа
        //1 - первый лагерь сталкеров
        //2 - место, где водятся артефакты(Галош)
        //3 - лагерь бандитов на лесной тропе (Ржавый)
        //4 - найти сталкера в канализации (Ржавый)
        //5 - задание по рации
        //6 - второй лагерь сталкеров
        //7 - задание батьки "батарейка"
        //8 - задание хари "разобраться с бандитами"
        //9 - туннели с военными, поиск Кэпа
        //10 - Ликвидировать учёного Маниковского. Кэп
        //11 - задание командования "прибыть в точку выхода"
        //12 - третий лагерь сталкеров. Найти ассистента учёного Кайназовского в убежище. Маниковский
        //13 - друзья беломора
        //14 - Найти компакт-диск в канализации. Шланг
        //15 - Отправиться в убежище второй группы и разобраться со сложившейся ситуацией. Кайназовский
        //16 - Без описания. Финальная локация
    }

    public static void loadHUDTexturesAndLocationCoorditates() {
        if (!HUDImagesLoaded) {
            loadLocationsCoordinates();

            try {
                int i;
                for (i = 0; i < 4; ++i)
                {
                    weaponHUDImages[i] = Image.createImage("/gamedata/textures/w" 
                            + i + ".png");
                }

                for (i = 0; i < 3; ++i)
                {
                    crosshairImages[i] = Image.createImage("/gamedata/textures/p" 
                            + i + ".png");
                }

                //Загрузка значка "замок" для закрытых дверей
                lockImage = Image.createImage("/gamedata/textures/lock.png"); 
                //Загрузка индикатора попадания по персонажу
                damageImage = Image.createImage("/gamedata/textures/dmgL.png"); 
                //Загрузка текстуры вспышки оружия при выстреле
                weaponFireImage = Image.createImage("/gamedata/textures/wm.png"); 
                //Загрузка текстуры с индикатором действия антирада
                antiradHUDImage = Image.createImage("/gamedata/textures/antirad.png"); 
                HUDImagesLoaded = true;
            } catch (Exception ex) {
            }
        }
    }

    //  ОРУЖЕЙНАЯ СИСТЕМА
    //Сама пушка
    private static void drawWeapon(byte weapId) {
        //Ссылка на изображение и его размеры берутся один раз:
        //раньше weaponHUDImages[weapId].getHeight() вызывался до 5 раз за кадр
        Image weaponImage = weaponHUDImages[weapId];
        int weaponHeight = weaponImage.getHeight();

        int var1 = SCREEN_HEIGHT - ResourceManager.getRectangleHeight(9) + 10;
        int x = SCREEN_WIDTH - weaponImage.getWidth();
        int y = var1 - weaponHeight;
        //рисуем вспышку от выстрела
        if (GameScene.shootShakeActive || Scripts.weaponFireflareHidden) {
            byte var4 = 0;
            byte var5 = 0;
            switch (weapId) {
                case 1:
                    var4 = 25;
                    var5 = 10;
                    break;
                case 2:
                    var4 = 10;
                    var5 = 25;
                    break;
                case 3:
                    var4 = 10;
                    var5 = 20;
            }

            graphics.drawImage(weaponFireImage,
                    x + var4 - (weaponFireImage.getWidth() >> 1),
                    y + var5 - (weaponFireImage.getHeight() >> 1), 0);
            Scripts.weaponFireflareHidden = false;
        }

        int timeToCompare;
        short timeDestination;
        if (Scripts.gunReloadInProcess) {
            timeToCompare = (int) GameScene.gameTimeUnpaused - Scripts.reloadingTimePassed;
            timeDestination = Scripts.timeToReload;
            if (timeToCompare <= timeDestination) {
                if (timeToCompare <= timeDestination / 2) {
                    y += (var1 - weaponHeight) * timeToCompare / timeDestination;
                } else {
                    y = var1 - weaponHeight * timeToCompare / timeDestination;
                }
            } else {
                Scripts.gunReloadInProcess = false;
            }
        }

        if (Scripts.gunSwitchInProcess) {
            timeToCompare = (int) GameScene.gameTimeUnpaused - Scripts.switchingGunTimePassed;
            timeDestination = Scripts.timeToSwitchWeapon;
            if (timeToCompare <= timeDestination) {
                if (timeToCompare <= timeDestination / 2) {
                    Image encasedImage = weaponHUDImages[Scripts.EncasedWeapon];
                    int encasedHeight = encasedImage.getHeight();

                    int var6 = var1 - encasedHeight;
                    int var7 = (var1 - encasedHeight - 10) * timeToCompare / timeDestination;
                    y = var6 + var7;
                    x = SCREEN_WIDTH - encasedImage.getWidth();
                    graphics.drawImage(encasedImage, x, y, 0);
                    return;
                }

                y = var1 - weaponHeight * timeToCompare / timeDestination;
            } else {
                Scripts.gunSwitchInProcess = false;
            }
        }

        //Рисуем само оружие
        graphics.drawImage(weaponImage, x, y, 0);
    }
    //Прицел
    /**@param activeObjUnderCursor уже посчитанный результат
     * GameScene.getActiveObjectIdUnderCursor(), чтобы не перебирать
     * объекты комнаты второй раз за кадр*/
    private static void drawCrosshair(byte type, boolean activeObjUnderCursor) {
        //Изображение и его размеры берём один раз: раньше getWidth()/getHeight()
        //на массиве вызывались до 8 раз за кадр
        Image crosshair = crosshairImages[type];
        int crosshairWidth = crosshair.getWidth();
        int crosshairHeight = crosshair.getHeight();

        int x = SCREEN_WIDTH / 2 - crosshairWidth / 2;
        int y = SCREEN_HEIGHT / 2 - crosshairHeight / 2;
        graphics.drawImage(crosshair, x, y, 0);
        //9.01.25 Добавлены чёрные области по краям от опт. прицела
        if (type == 2) {//Если используется оптический прицел
            //Заливаем окружение прицела чёрным цветом
            graphics.setColor(0, 0, 0);
            int w1 = (SCREEN_WIDTH - crosshairWidth) / 2;
            //Левый край
            graphics.fillRect(0, 0, w1, SCREEN_HEIGHT);
            int h1 = (SCREEN_HEIGHT - crosshairHeight) / 2;
            //Верхний центр и вправо
            graphics.fillRect(w1, 0, crosshairWidth + w1, h1);
            //Правый край и вниз
            graphics.fillRect(SCREEN_WIDTH - w1, h1, w1, SCREEN_HEIGHT - h1);
            //Нижний центр
            graphics.fillRect(w1, SCREEN_HEIGHT - h1, crosshairWidth, h1);
        }
        //9.01.25
        if (activeObjUnderCursor && type == 0) {
            int var3;
            if ((var3 = getNPCNameTextId2(GameScene.getActivableObjState(GameScene.activableObjIdUnderCursor))) == -1) {
                return;
            }

            x = SCREEN_WIDTH / 2 - TextCreator.getWideLineWidth(0, var3) / 2 + 5;
            y -= TextCreator.getSymbolHeight(0);
            TextCreator.drawLineByAnchor(0, var3, x, y, 0);//check var3
        }

    }
    //Или замок, по ситуации
    private static void DrawLockAtCenter() {
        if (GameScene.isBotDeathAnimFinished) {
            graphics.drawImage(lockImage, SCREEN_WIDTH / 2 - lockImage.getWidth() / 2, SCREEN_HEIGHT / 2 - lockImage.getHeight() / 2, 0);
        }

    }
    //Если продамажили
    public static void drawDamageIndicatorAndHealthBar(boolean insideInv) {
        graphics.setClip(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        if (playerDamaged && !insideInv) {
            if (GameScene.gameTimeUnpaused >= (long) timeToDisplayDamageIndicator) {
                playerDamaged = false;
            }

            //Размеры индикатора считаем один раз вместо шести вызовов
            int dmgWidth = damageImage.getWidth();
            int dmgHeight = damageImage.getHeight();
            int dmgY = SCREEN_HEIGHT / 2 - dmgHeight / 2;

            boolean bothSides = GameScene.damageEffect;
            boolean fromRight = bothSides || GameScene.playerDamagedFromRightSide();
            boolean drawLeft = bothSides || fromRight;
            boolean drawRight = bothSides || !fromRight;

            if (drawLeft) {
                graphics.drawImage(damageImage, 0, dmgY, 0);
            }

            if (drawRight) {
                graphics.drawRegion(damageImage, 0, 0, dmgWidth, dmgHeight, 2,
                        SCREEN_WIDTH - dmgWidth, dmgY, 0);
            }
        }

        int barWidth = 55 * Scripts.playerHealth / Scripts.playerMaxHealth;
        int barX;
        int barY;
        int halfBarHeight = ResourceManager.getRectangleHeight(11) / 2 - 1;

        if (insideInv) {
            //Один вызов вместо двух: раньше на каждый кадр создавалось
            //по два int[4] только ради x и y
            ResourceManager.getRectangleParamsInto(38, 7, 0, rectScratch);
            barX = rectScratch[0] + ResourceManager.getRectangleWidth(11);
            barY = rectScratch[1] + halfBarHeight;
        } else {
            ResourceManager.getRectangleParamsInto(11, 1, 0, rectScratch);
            barX = rectScratch[0] + 1;
            barY = rectScratch[1] + halfBarHeight;
        }

        //Полоска здоровья: тёмная/светлая/тёмная линии по 1 пикселю
        graphics.setColor(HEALTH_BAR_DARK);
        graphics.fillRect(barX, barY, barWidth, 1);
        graphics.setColor(HEALTH_BAR_LIGHT);
        graphics.fillRect(barX, barY + 1, barWidth, 1);
        graphics.setColor(HEALTH_BAR_DARK);
        graphics.fillRect(barX, barY + 2, barWidth, 1);
    }
    //Если ширнулись антирадом
    private static void drawAntiradIndicator() {
        int halfHeight = ResourceManager.getRectangleHeight(12) / 2 - 1;

        ResourceManager.getRectangleParamsInto(12, 0, 0, rectScratch);
        int imageX = rectScratch[0];

        ResourceManager.getRectangleParamsInto(12, 1, 0, rectScratch);
        int barY = rectScratch[1] + halfHeight;
        int barX = rectScratch[0] + 1;

        int barWidth = 55 * Scripts.AntiradDuration / 20000;
        graphics.drawImage(antiradHUDImage, imageX, barY - halfHeight, 0);

        graphics.setColor(ANTIRAD_BAR_DARK);
        graphics.fillRect(barX, barY, barWidth, 1);
        graphics.setColor(ANTIRAD_BAR_LIGHT);
        graphics.fillRect(barX, barY + 1, barWidth, 1);
        graphics.setColor(ANTIRAD_BAR_DARK);
        graphics.fillRect(barX, barY + 2, barWidth, 1);
    }
    /**Патроны в магазине и объём магазина*/
    private static void drawWeaponHUD() {
        //getRectangleHeight() каждый раз лезет через три уровня индексов,
        //поэтому кэшируем результат в локальной переменной
        int panelHalfHeight = ResourceManager.getRectangleHeight(8) >> 1;

        graphics.setColor(0);
        graphics.fillRect(0, SCREEN_HEIGHT - panelHalfHeight, SCREEN_WIDTH, panelHalfHeight);
        
        //интерфейс игровой сцены. Патроны, здоровье, кнопки, рамка
        //ResourceManager.drawUserInterfaceItems(graphics, 37, 0, 0);
        //Адаптивная реализация
        ModChanges.drawAdaptiveUI(graphics, 37, 0, 0);
        
        int ammoBoxHeight = ResourceManager.getRectangleHeight(13);
        int var0 = SCREEN_WIDTH / 2 - 36 + 7;
        int var1 = SCREEN_HEIGHT - ammoBoxHeight;

        short rightSoftText;
        if (Scripts.ItemWalkieTalkieInInventaryBool) {
            rightSoftText = 388;//рация
        } else if (Scripts.playerCanLeaveLevel) {
            rightSoftText = 38;//карта
        } else {
            rightSoftText = 389;//оружие
        }

        //Раньше левая софт-кнопка рисовалась дважды подряд одним и тем же
        //вызовом - лишняя отрисовка текста каждый кадр
        drawSoftButtonNames(1, 0, 1, true);//меню/menu
        drawSoftButtonNames(0, 1, rightSoftText, true);

        int ammo = Scripts.playerWeaponsAmmo[Scripts.playerActiveWeapon];
        int var3 = TextCreator.getWideLineWidth(1, 377); //символ /
        int var4 = var0 + 24 - (ammo / 10 > 0 ? var3 * 2 : var3 + 1);
        int yCoord = var1 + ammoBoxHeight / 2 - TextCreator.getSymbolHeight(1) / 2;
        TextCreator.drawNumber(1, ammo, var4, yCoord, 0);
        int var6 = var0 + 24;
        TextCreator.drawLineByAnchor(1, 377, var6, yCoord, 0);// символ /
        int xCoord = var0 + 24 + var3;
        byte magSize;
        switch (Scripts.playerActiveWeapon) {
            case 0:
                magSize = 12;
                break;
            case 1:
                magSize = 30;
                break;
            case 2:
                magSize = 20;
                break;
            case 3:
                magSize = 25;
                break;
            default:
                magSize = 0;
        }

        TextCreator.drawNumber(1, magSize, xCoord, yCoord, 0);
    }

    //  ДИАЛОГОВАЯ СИСТЕМА
    /** Делит каждую фразу всех участников диалога на линии с помощью пробелов
    и переносов строк, по схеме:<pre>[номер фразы][номер линии][0] - начало строки
    *[номер фразы][номер линии][1] - конец строки</pre>*/
    public static void getDialogLinesBreaks() {
        offScreenAnswers = 0;
        int length;
        //Создание двойного массива размером в число реплик
        dialogLinesBreaks = new Vector[length = Scripts.phracesIdArray.length];
        dialogLinesBreaksColor = new byte[length];

        for (byte i = 0; i < length; ++i) {
            if (Scripts.phracesIdArray[i] != -1) {
                dialogLinesBreaks[i] = TextCreator.splitOnLines(Scripts.phracesIdArray[i], ModChanges.dialogDrawWidth, 0);
                dialogLinesBreaksColor[i] = 0;
            } else {
                dialogLinesBreaksColor[i] = -1;
            }
        }

    }

    /**Возвращает разбивку фразы на строки, пересчитывая её только если
     * она ещё не посчитана или посчитана для другого цвета шрифта.
     * Раньше splitOnLines вызывался для каждого ответа каждый кадр -
     * это десятки Vector и int[2] в секунду плюс полный проход по тексту*/
    private static Vector getCachedLinesBreaks(int phraceId, int color) {
        if (dialogLinesBreaks[phraceId] == null
                || dialogLinesBreaksColor[phraceId] != (byte) color) {
            dialogLinesBreaks[phraceId] = TextCreator.splitOnLines(
                    Scripts.phracesIdArray[phraceId], ModChanges.dialogDrawWidth, color);
            dialogLinesBreaksColor[phraceId] = (byte) color;
        }

        return dialogLinesBreaks[phraceId];
    }
    //Сбрасываем время промотки текста
    public static void resetNPCPhraseOffsetByTime() {
        refTime = (int) System.currentTimeMillis();
        yNPCReplicOffsetRelativeToWindow = 0;
        npcPhrasesTimePassed = 0;
    }
    //Рисуем текущую реплику нпс в диалоге с ним
    private static void drawNPCPhrase() {
        int symbHeight = TextCreator.getSymbolHeight(0);
        int windowLinesCapacity = 92 / symbHeight;
        //Индекс и размер вычисляем один раз вместо четырёх обращений подряд
        int npcPhraceId = Scripts.currentNpcPhrase * 2;
        Vector npcLines = dialogLinesBreaks[npcPhraceId];
        int npcLineCount = npcLines.size();
        int phraceHeight = symbHeight * npcLineCount;
        //включить промотку текста, если он выходит за рамки
        if (npcLineCount > windowLinesCapacity) {
            int timePassed;
            if ((timePassed = (int) (System.currentTimeMillis() - (long) refTime)) >= 4000 && timePassed - npcPhrasesTimePassed >= 200) {
                npcPhrasesTimePassed = timePassed;
                //скорость промотки
                yNPCReplicOffsetRelativeToWindow += symbHeight / 4;
                yNPCReplicOffset = 24 + symbHeight - yNPCReplicOffsetRelativeToWindow;
                if (yNPCReplicOffsetRelativeToWindow > phraceHeight) {
                    yNPCReplicOffset = 24 + symbHeight;
                    resetNPCPhraseOffsetByTime();
                }
            }
        } else {
            yNPCReplicOffset = 24 + symbHeight;
        }

        graphics.setClip(20, 24 + symbHeight, ModChanges.dialogDrawWidth, 91);
        TextCreator.drawReplicInsideFrame(Scripts.phracesIdArray[npcPhraceId], 20, yNPCReplicOffset, 0, 0, graphics, 0, -1, npcLines);
    }
    //Рисуем ответы главгероя, если они есть
    private static void drawPlayerAnswers() {
        boolean militaryDialog = Scripts.currentDialogId == 21;//military, unskippable
        graphics.setClip(20, yPlayerAnswersStart, ModChanges.dialogDrawWidth, 91);
        //Если диалог не закончен и есть о чём говорить
        if (!Scripts.dialogCompleted && Scripts.dialogStructure.length != 0) {
            int var1 = 0;
            int yAnswersOffset = yPlayerAnswersStart;
            byte answersNumber = Scripts.dialogStructure[Scripts.givenAnswersCount];
            
            //Рисуем каждый ответ по порядку
            for (byte answer = 0; answer < answersNumber; ++answer) {
                //1 серый текст, 0 - выделенный
                int color = answer != Scripts.selectedAnswer && !militaryDialog ? 1 : 0;
                int phraceId = (Scripts.currentNpcPhrase + var1) * 2 + 1;
                byte var8 = Scripts.givenAnswersCount + 1 + var1 > Scripts.dialogStructure.length - 1 ? 0 : Scripts.dialogStructure[Scripts.givenAnswersCount + 1 + var1];
                var1 += var8 > 1 ? var8 + 1 : var8;
                //Разбивка берётся из кэша, пересчитывается только при смене цвета
                Vector answerLines = getCachedLinesBreaks(phraceId, color);
                int answerLineCount = answerLines.size();
                int symbolHeight = TextCreator.getSymbolHeight(color);
                int var10 = yAnswersOffset;
                boolean moreThanOneAnswer = Scripts.selectedAnswer != previousAnswer;
                previousAnswer = Scripts.selectedAnswer;
                if (moreThanOneAnswer) {
                    highlightCurrentAnswer = false;
                }

                boolean answerIsOffscreen = yAnswersOffset + answerLineCount * symbolHeight >= yAnswersWindowCapacity;
                //Если выбранный ответ зашёл за рамку
                if (yAnswersOffset - offsetFromPreviousAnswer < yPlayerAnswersStart && answer == Scripts.selectedAnswer && !militaryDialog) {
                    offsetFromPreviousAnswer = 0;
                }

                if (answerIsOffscreen && !highlightCurrentAnswer) {
                    color = 1;
                }

                //Ответы в разговоре по рации всегда выделены
                if (militaryDialog) {
                    color = 0;
                }

                if (militaryDialog && answerIsOffscreen) {
                    ++offScreenAnswers;
                    if (offScreenAnswers >= 50) {//50
                        offsetFromPreviousAnswer += symbolHeight >> 3;
                        if (yAnswersOffset + answerLineCount * symbolHeight - offsetFromPreviousAnswer <= yPlayerAnswersStart + 46) {
                            offsetFromPreviousAnswer = 0;
                            offScreenAnswers = 0;
                        }
                    }
                }

                TextCreator.drawReplicInsideFrame(Scripts.phracesIdArray[phraceId], 20, yAnswersOffset - offsetFromPreviousAnswer, 0, color, graphics, 0, -1, answerLines);
                yAnswersOffset = yAnswersOffset + answerLineCount * symbolHeight + symbolHeight / 2;
                if (answerIsOffscreen && answer == Scripts.selectedAnswer && !highlightCurrentAnswer && !militaryDialog) {
                    offsetFromPreviousAnswer = var10 + answerLineCount * symbolHeight - yAnswersWindowCapacity;
                    highlightCurrentAnswer = true;
                    return;
                }
            }
        }

    }
    //Получить имя нпс через текущий диалог
    private static short getNpcNameTextId() {
        switch (Scripts.currentDialogId) {
            case 4:
                return (short) 340;//Wonk
            case 5:
                return (short) 339;//Fence
            case 6:
                return (short) 337;//Rusty
            case 7:
                return (short) 338;//Galosh
            case 8:
                return (short) 343;//Mole
            case 9:
                return (short) 345;//Parent
            case 10:
                return (short) 344;//Muzzle
            case 11:
                return (short) 348;//Gutalin
            case 12:
                return (short) 350;//Hose
            case 13:
                return (short) 349;//Belomor
            case 14:
                return (short) 351;//Kainazovskiy
            case 15:
                return (short) 342;//Coward
            case 16:
                return (short) 341;//Whistler
            case 17:
                return (short) 347;//Manikovskiy
            case 18:
                return (short) 346;//Cap
            case 19:
                return (short) 352;//Kobold
            case 20:
                return (short) 353;//Ghost
            case 21:
                return (short) 387;//RADIO
            default:
                return (short) -1;
        }
    }
    //Получить имя нпс через ID диалога
    private static short getNPCNameTextId2(int dialogId) {
        switch (dialogId) {
            case 4:
                return (short) 340;
            case 5:
                return (short) 339;
            case 6:
                return (short) 337;
            case 7:
                return (short) 338;
            case 8:
                return (short) 343;
            case 9:
                return (short) 345;
            case 10:
                return (short) 344;
            case 11:
                return (short) 348;
            case 12:
                return (short) 350;
            case 13:
                return (short) 349;
            case 14:
                return (short) 351;
            case 15:
                return (short) 342;
            case 16:
                return (short) 341;
            case 17:
                return (short) 347;
            case 18:
                return (short) 346;
            case 19:
                return (short) 352;
            case 20:
                return (short) 353;
            case 21:
                return (short) 387;
            default:
                return (short) -1;
        }
    }
    //Рисуем рамку диалогового окна
    private static void drawDialogUI() {
        graphics.setColor(0);
        graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        if (Scripts.phracesIdArray != null && Scripts.dialogStructure != null) {

            ResourceManager.drawUserInterfaceItems(graphics, 35, 0, -3);
            int yDest = 10;
            short nameId;
            if ((nameId = getNpcNameTextId()) == 387) {
                //Пять вызовов подряд создавали десять временных int[4]
                //на каждый кадр диалога по рации
                int heightSum = -12;
                for (int part = 6; part <= 10; part++) {
                    ResourceManager.getRectangleParamsInto(2, part, 0, rectScratch);
                    heightSum += rectScratch[3];
                }

                yDest = 10 + heightSum;
            }

            TextCreator.drawLineByAnchor(0, nameId, 15, yDest, 0);
            drawSoftButtonNames(0, 1, 371, true);
            drawNPCPhrase();
            drawPlayerAnswers();
        }

    }
    //Софтовые клавиши. 1.1 не работают, как и 0.0
    public static void drawSoftButtonNames(int drawLeft, int left0right1, 
            int textId, boolean uiAlreadyDrawn) {
        if (drawLeft != 1 && left0right1 != 1) return;

        //Метрики кнопки считаем один раз на вызов
        int softButtonWidth = ResourceManager.getRectangleWidth(8);
        int softButtonHeight = ResourceManager.getRectangleHeight(8);
        int height = SCREEN_HEIGHT - softButtonHeight + (uiAlreadyDrawn ? 1 : 2);
        int width;

        if (drawLeft == 1) {
            if (!uiAlreadyDrawn) {
                ResourceManager.drawUserInterfaceItems(graphics, 8, 0, 0);
            }

            width = softButtonWidth / 4;

            if (textId != -1) {
                int color = GameScene.currentGameState == 1 ? 1 : 0;
                TextCreator.drawLineByAnchor(color, textId, width, height, 0);
            }
        } else {
            if (!uiAlreadyDrawn) {
                ResourceManager.drawUserInterfaceItems(graphics, 9, 0, 0);
            }

            width = SCREEN_WIDTH - 3 * softButtonWidth / 4;

            if (textId != -1) {
                //id 389: оружие
                boolean grayed = GameScene.currentGameState == 1
                        || (textId == 389
                            && !Scripts.isItemEquipped((short) 117)
                            && !Scripts.isItemEquipped((short) 118)
                            && !Scripts.isItemEquipped((short) 119));

                TextCreator.drawLineByAnchor(grayed ? 1 : 0, textId, width, height, 0);
            }
        }
    }

    private static int getScrollX()
    {
        int scrollX = 0;
        int mapWidth = ResourceManager.interfaceImages[12].getWidth();
        int locCoordX = locationsCoordinates[GameScene.nextLocation][0];
        //Ничего не скроллим, если карта меньше разрешения экрана
        if (SCREEN_WIDTH>=mapWidth)
        {
            return scrollX;
        }
        //Если координата точки - правее середины карты
        if (locCoordX>mapWidth/2)
        {
            scrollX+=Math.max(TEXT_TARGET_WIDTH-20, (mapWidth/2)-locCoordX-20);
        }//Или если левее
        else if (locCoordX<mapWidth/2)
        {
            scrollX-=Math.max(TEXT_TARGET_WIDTH-20, (mapWidth/2)-locCoordX-20);
        }
        
        //Если скроллим больше половины - вернуть половину скролла
        if(scrollX>((mapWidth-SCREEN_WIDTH)/2)+3)
        {
            scrollX=(mapWidth-SCREEN_WIDTH)/2+3;
        }
        //Если больше половины в обратную сторону
        else if(scrollX< -((mapWidth-SCREEN_WIDTH)/2)+3)
        {
            scrollX= -((mapWidth-SCREEN_WIDTH)/2)+3;
        }
        return scrollX;
    }
    
    private static int getScrollY()
    {
        int scrollY = 0;
        int mapHeight = ResourceManager.interfaceImages[12].getHeight();
        int locCoordY = locationsCoordinates[GameScene.nextLocation][1];
        if (SCREEN_HEIGHT>=mapHeight)
        {
            return scrollY;
        }
        if (locCoordY>mapHeight/2)
        {
            scrollY-=(mapHeight/2)-locCoordY;
        }
        else if (locCoordY<mapHeight/2)
        {
            scrollY-=(mapHeight/2)-locCoordY-30;
        }
        
        
        if(scrollY>((mapHeight-SCREEN_HEIGHT)/2)+20)
        {
            scrollY=((mapHeight-SCREEN_HEIGHT)/2)+20;
        }
        else if(scrollY< -((mapHeight-SCREEN_HEIGHT)/2)+10)
        {
            scrollY= -(((mapHeight-SCREEN_HEIGHT)/2)+10);
        }
        return scrollY;
    }
    
    //  ГЛОБАЛЬНАЯ КАРТА
    //Отрисовка самого пда
    private static void drawPDA() {
        graphics.setClip(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        graphics.setColor(0);
        graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        //original pda
        //graphics.drawImage(ResourceManager.interfaceImages[12], 0, 3, 0);
        //drawLinesForPDA();
        
        //***Return of old pda
        //draw pda's interface
        //ResourceManager.drawUserInterfaceItems(graphics, 41, 0, 0);
        
        //map
        //Adaptive zoom
        int scrollX = getScrollX();
        int scrollY = getScrollY();
        //
        graphics.drawImage(ResourceManager.interfaceImages[12], ModChanges.getCenteredVarUpscale(0, false)-scrollX, ModChanges.getCenteredVarUpscale(3, true)-scrollY, 0);
        drawLinesForPDA();
        
        //bottom panel
        ModChanges.drawAdaptiveUI(graphics, 3, 7, 290);
        //ResourceManager.drawUserInterfaceItems(graphics, 3, 7, 290);
        
        //frame
        ModChanges.drawAdaptiveUI(graphics, 1, 0, 0);
        //ResourceManager.drawUserInterfaceItems(graphics, 1, 0, 0);
        
        
        //draw button
        ModChanges.drawAdaptiveUI(graphics, 9, 0, 0);
        //ResourceManager.drawUserInterfaceItems(graphics, 9, 0, 0);
        
        //top panel
        ModChanges.drawAdaptiveUI(graphics, 5, 3, 1);
        //ResourceManager.drawUserInterfaceItems(graphics, 5, 3, 1);
        //word "КАРТА"
        ModChanges.drawAdaptiveUI(graphics, 83, 0, 0);
        //ResourceManager.drawUserInterfaceItems(graphics, 83, 0, 0);
        //
        //красный цвет
        graphics.setColor(16711680);
        

        for (byte locId = 0; locId < 17; ++locId) {//17
            if (Scripts.checkLocationAvailability(locId) || locId == GameScene.currentLocation || locId == previousLocation) {
                if (locId != 0) {
                    if (!GameScene.locationCompleted[locId]&&!GameScene.locationCampMark[locId]) {
                        ResourceManager.drawUserInterfacePart(graphics, 58, 
                                ModChanges.getCenteredVarUpscale(locationsCoordinates[locId][0] - 5-scrollX, false) , 
                                ModChanges.getCenteredVarUpscale(locationsCoordinates[locId][1] - 5-scrollY, true), 0);
                    }
                    else if (!GameScene.locationCampMark[locId] && GameScene.locationTaskMark[locId] && GameScene.locationCompleted[locId]) {
                        ResourceManager.drawUserInterfacePart(graphics, 59, 
                                ModChanges.getCenteredVarUpscale(locationsCoordinates[locId][0] - 5-scrollX, false), 
                                ModChanges.getCenteredVarUpscale(locationsCoordinates[locId][1] - 5-scrollY, true), 0);
                    }
                    else
                    {
                        ResourceManager.drawUserInterfacePart(graphics, 60, 
                                ModChanges.getCenteredVarUpscale(locationsCoordinates[locId][0] - 4-scrollX, false), 
                                ModChanges.getCenteredVarUpscale(locationsCoordinates[locId][1] - 4-scrollY, true), 0);
                    }
                }
            }
        }

        drawLocationName();
        
        //bottom panel
        ModChanges.drawAdaptiveUI(graphics, 3, 7, 290);
        //ResourceManager.drawUserInterfaceItems(graphics, 3, 7, 290);
        
        //frame
        ModChanges.drawAdaptiveUI(graphics, 1, 0, 0);
        //ResourceManager.drawUserInterfaceItems(graphics, 1, 0, 0);
        
        
        //draw button
        ModChanges.drawAdaptiveUI(graphics, 9, 0, 0);
        //ResourceManager.drawUserInterfaceItems(graphics, 9, 0, 0);
        
        //top panel
        ModChanges.drawAdaptiveUI(graphics, 5, 3, 1);
        //ResourceManager.drawUserInterfaceItems(graphics, 5, 3, 1);
        //word "КАРТА"
        ModChanges.drawAdaptiveUI(graphics, 83, 0, 0);
        
        //Идти (GO)
        drawSoftButtonNames(0, 1, 390, true);
    }
    //Анимируем переход по карте
    public static void ActivateTransitAnimation() {
        transitStartTime = (int) System.currentTimeMillis();
        previousLocation = (byte) GameScene.currentLocation;
        IsTransitActive = true;
    }
    //Рисуем линии, указывающие на нужную нам позицию
    private static void drawLinesForPDA() {
        //fix for overlapping lines
        //graphics.setClip(3, 17, SCREEN_WIDTH-6, SCREEN_HEIGHT-38);
        //
        
        //Adaptive zoom
        int scrollX = getScrollX();
        int scrollY = getScrollY();
        //
        
        graphics.setColor('\uff00');
        int x_start;
        int y_start;
        int x_end;
        int y_end;
        if (IsTransitActive) {
            x_start = (int) System.currentTimeMillis() - transitStartTime;
            y_start = locationsCoordinates[previousLocation][0];
            x_end = locationsCoordinates[previousLocation][1];
            y_end = locationsCoordinates[GameScene.nextLocation][0];
            int y_second_start = locationsCoordinates[GameScene.nextLocation][1];
            int var5 = (int) Math.sqrt((double) ((y_end - y_start) * (y_end - y_start) + (y_second_start - x_end) * (y_second_start - x_end)));
            int var6 = 1000 * var5 / 30;
            int x_second_end;
            int y_second_end;
            if (x_start <= var6 && var6 > 0) {
                x_second_end = y_start + (y_end - y_start) * x_start / var6;
                y_second_end = x_end + (y_second_start - x_end) * x_start / var6;
                ResourceManager.drawUserInterfacePart(graphics, 61, ModChanges.getCenteredVarUpscale(x_second_end, false)-scrollX, ModChanges.getCenteredVarUpscale(y_second_end, true)-scrollY, 0);
            } else {
                //вертикальная линия верхняя половина
                y_end = locationsCoordinates[GameScene.nextLocation][0];
                x_second_end = locationsCoordinates[GameScene.nextLocation][0];
                y_second_end = SCREEN_HEIGHT;
                graphics.drawLine(y_end, 0, x_second_end, y_second_end);
                
                
                //горизонтальная линия левая половина
                y_second_start = locationsCoordinates[GameScene.nextLocation][1];
                x_second_end = SCREEN_WIDTH;
                y_second_end = locationsCoordinates[GameScene.nextLocation][1];
                graphics.drawLine(0, y_second_start, x_second_end, y_second_end);
                
                
                
                IsTransitActive = false;
                IsTransitWasCompleted = true;
                previousLocation = -1;
            }
        }
        //vertical line top
        x_start = ModChanges.getCenteredVarUpscale(locationsCoordinates[GameScene.nextLocation][0], false)-scrollX;
        x_end = ModChanges.getCenteredVarUpscale(locationsCoordinates[GameScene.nextLocation][0], false)-scrollX;
        y_start = ModChanges.getCenteredVarUpscale(locationsCoordinates[GameScene.nextLocation][1], true)-scrollY;
        y_end = SCREEN_HEIGHT;
        graphics.drawLine(x_start, 0, x_end, y_start-6);
        //bottom part
        graphics.drawLine(x_start, y_start+5, x_end, y_end);
        
        //horizontal line left
        
        x_end = SCREEN_WIDTH;
        y_end = ModChanges.getCenteredVarUpscale(locationsCoordinates[GameScene.nextLocation][1], true)-scrollY;
        graphics.drawLine(0, y_start, x_start-6, y_end);
        //right part
        graphics.drawLine(x_start+6, y_start, x_end, y_end);
    }
    //Рисуем название выделенной локации
    private static void drawLocationName() {
        //Названия сюж.локаций начинаются с 354 индекса
        int locationName = Scripts.getLocationNameId((byte) GameScene.nextLocation) + 354;
        textLinesStartsEnds = TextCreator.splitOnLines(locationName, TEXT_TARGET_WIDTH, 0);
        
        if (GameScene.nextLocation == 0) {
            textLinesStartsEnds = TextCreator.splitOnLines(385, TEXT_TARGET_WIDTH, 0);
            locationName = 385;
        }
        if (GameScene.locationCampMark[GameScene.nextLocation] && (GameScene.nextLocation == 1 
                || GameScene.nextLocation == 6
                || GameScene.nextLocation == 12))
        {
            locationName = 386;
            textLinesSpecialStartsEnds = TextCreator.splitOnLines(386, TEXT_TARGET_WIDTH, 0);
            textLinesStartsEnds = textLinesSpecialStartsEnds;
        }
            
        //Adaptive interface
        //Adaptive zoom
        int scrollX = getScrollX();
        int scrollY = getScrollY();
        //
        
        int locCoordY = ModChanges.getCenteredVarUpscale(locationsCoordinates[GameScene.nextLocation][1]-scrollY, true);
        int locCoordX = ModChanges.getCenteredVarUpscale(locationsCoordinates[GameScene.nextLocation][0]-scrollX, false);
        
        //Если цель слишком низко
        int yStart;
        if(locCoordY>=SCREEN_HEIGHT/2)
        {
            yStart = locCoordY-
                    TextCreator.getSymbolHeight(0) * (textLinesStartsEnds.size() + 1);
            if(SCREEN_HEIGHT<240) yStart = locCoordY-(TextCreator.getSymbolHeight(0) * textLinesStartsEnds.size())-3;
        }
        else
        {
            yStart = locCoordY+
                    TextCreator.getSymbolHeight(0);
            if(SCREEN_HEIGHT<240) yStart = locCoordY+3;
            
        }
        
        //Если цель не помещается с правой стороны
        int xStart;
        if(locCoordX>=SCREEN_WIDTH/2)
        {
            //Однострочный текст
            xStart = locCoordX-TextCreator.getWidestLineWidth(locationName, TEXT_TARGET_WIDTH, 0)-10;
            if(SCREEN_WIDTH<240) xStart = locCoordX-TextCreator.getWidestLineWidth(locationName, TEXT_TARGET_WIDTH, 0);
        }
        else
        {
            xStart = locCoordX+10;
            if(SCREEN_WIDTH<240) xStart = locCoordX+2;
        }
        
        //xStart = 
        //yStart = 

        //Если мы ещё не покинули место крушения вертолёта
        if (GameScene.nextLocation == 0) {
            //385 = Место крушения
            TextCreator.drawReplicInsideFrame(385, 
                    xStart, yStart, 0, 0, graphics, 0, -1, textLinesStartsEnds);
        } 
        //Обычная процедура отрисовки названия локации
        else if (locationName >= 354 && locationName < 367) {
            TextCreator.drawReplicInsideFrame(locationName, 
                    xStart, yStart, 0, 0, graphics, 0, -1, textLinesStartsEnds);
        } 
        //По сути-то, костыль для названия первого лагеря, 
        //срабатывающий из всех трёх
        else if (GameScene.nextLocation == 1 
                || GameScene.nextLocation == 6 
                || GameScene.nextLocation == 12) {
            //386 id: Лагерь
            TextCreator.drawReplicInsideFrame(386, 
                    xStart, yStart, 0, 0, graphics, 0, -1, textLinesSpecialStartsEnds);
        }
    }

    //  ОПОВЕЩЕНИЕ ПО ЦЕНТРУ ЭКРАНА
    //ПРОДОЛЖЕНИЕ СЛЕДУЕТ
    private static void drawToBeContinued() {
        graphics.setClip(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        graphics.setColor(0);
        graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        TextCreator.drawLineByAnchor(0, 368, SCREEN_WIDTH / 2 - TextCreator.symbolWidth[0][10] * 11 / 2 - 5, SCREEN_HEIGHT / 2 - TextCreator.symbolHeight[0], 0);
        TextCreator.drawLineByAnchor(0, 369, SCREEN_WIDTH / 2 - TextCreator.symbolWidth[0][10] * 7 / 2 - 5, SCREEN_HEIGHT / 2 + TextCreator.symbolHeight[0], 0);
    }
    //ИГРА ОКОНЧЕНА
    private static void drawGameOver() {
        graphics.setClip(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        graphics.setColor(0);
        graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        TextCreator.drawLineByAnchor(0, 370, SCREEN_WIDTH / 2 - TextCreator.symbolWidth[0][10] * 9 / 2, SCREEN_HEIGHT / 2, 0);
    }
    //ЗАГРУЗКА
    private static void drawLoadingText() {
        graphics.setColor(0);
        graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        TextCreator.drawLineByAnchor(0, 41, SCREEN_WIDTH / 2 - 20, SCREEN_HEIGHT / 2 - TextCreator.getSymbolHeight(0) / 2, 0);
    }

    //  ИНТРО
    //Подготовка
    public static void prepareIntroText() {
        introTextLinesStartsEnds = TextCreator.splitOnLines(ModChanges.startingintroduction, 135, 0);
        textTimeToRoll = (introTextLinesStartsEnds.size() - 1) * 2000;
        textRollsInterval = (int) System.currentTimeMillis() - 3000;
    }
    //Отрисовка
    private static void drawIntroText() {
        int textHeight = introTextLinesStartsEnds.size() * TextCreator.getSymbolHeight(0);
        int y = 70;
        int time = (int) (System.currentTimeMillis() - (long) textRollsInterval);
        boolean timeRanOut = false;
        if (time >= 6000) {
            time -= 6000;
            timeRanOut = true;
        }

        //Эта красота возвращает промотку текста в начало, когда время истекает
        int timePassed = textTimeToRoll;
        if (timeRanOut) {
            if (time > timePassed) {
                introRolledFully = true;
                return;
            }

            y = 70 - textHeight * time / timePassed;
        }

        graphics.setColor(0);
        graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        ResourceManager.drawUserInterfaceItems(graphics, 44, 0, 0);
        graphics.setClip(58, 70, 135, 185);
        TextCreator.drawReplicInsideFrame(ModChanges.startingintroduction, 
                58, y, 0, 0, graphics, 0, -1, introTextLinesStartsEnds);
        graphics.setClip(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
    }

    //  ДЕНЬГИ
    //Сбрасываем счётчик и даём отрисоваться значению
    public static void allowShowingTakenMoney() {
        moneyTakenCount = 0;
        showMoneyTaken = true;
    }
    //Отрисовка поднятых денег (тут был какой-то баг, который я так и не исправил)
    private static void drawMoneyTaken() {
        ++moneyTakenCount;
        if (moneyTakenCount <= MathUtils.fps) {
            byte timeToShow = 2;
            if (Scripts.MoneyTaken < 100) {
                timeToShow = 2;
            }

            if (Scripts.MoneyTaken < 1000) {
                timeToShow = 3;
            }

            if (Scripts.MoneyTaken >= 1000) {
                timeToShow = 4;
            }

            int textWidth = 6 * timeToShow;
            int x = SCREEN_WIDTH - textWidth;
            int y = SCREEN_HEIGHT / 2;
            TextCreator.drawNumber(0, Scripts.MoneyTaken, x, y, 0);
            TextCreator.drawLineByAnchor(0, 66, SCREEN_WIDTH - 6, y, 0);
        } else {
            moneyTakenCount = 0;
            showMoneyTaken = false;
        }
    }

    public static void updatePlayerHUDState() {
        if (GameScene.currentGameState != 0 && GameScene.currentGameState != 13 && GameScene.currentGameState != -2) {
            if (GameScene.currentGameState == 14) {
                drawIntroText();
                //next/дальше
                drawSoftButtonNames(0, 1, 371, true);
            } else if (!Scripts.endingCutscene) {
                if (GameScene.currentGameState == 11) {
                    drawToBeContinued();
                } else if (GameScene.currentGameState == 4) {
                    drawGameOver();
                } else if (GameScene.currentGameState == 5) {
                    drawPDA();
                } else if (GameScene.currentGameState == 9) {
                    drawDialogUI();
                } else {
                    if (!GameScene.useThirdPerson) {
                        if (!Scripts.OpticalSight) {
                            drawWeapon(Scripts.playerActiveWeapon);

                            //Результат сохраняем: раньше getActiveObjectIdUnderCursor()
                            //перебирал объекты комнаты дважды за кадр -
                            //здесь и повторно внутри drawCrosshair
                            boolean activeObjUnderCursor = GameScene.getActiveObjectIdUnderCursor();

                            if (!activeObjUnderCursor && !GameScene.getOpenDoorIdUnderCursor()) {
                                if (doorLocked) {
                                    DrawLockAtCenter();
                                } else {
                                    drawCrosshair((byte) 1, false);
                                }
                            } else {
                                drawCrosshair((byte) 0, activeObjUnderCursor);
                            }
                        } else {
                            drawCrosshair((byte) 2, false);
                        }
                    }

                    drawWeaponHUD();
                    drawDamageIndicatorAndHealthBar(false);
                    if (Scripts.IsAntiradIsUsed) {
                        drawAntiradIndicator();
                    }

                    if (showMoneyTaken) {
                        drawMoneyTaken();
                    }

                }
            }
        } else {
            drawLoadingText();
        }
    }

    static {
        Font.getFont(0, 2, 16);
        Font.getFont(0, 0, 8);
        Font.getFont(0, 1, 8);
        yPlayerAnswersStart = SCREEN_HEIGHT / 2 + 12;
        yAnswersWindowCapacity = yPlayerAnswersStart + 92;
        TEXT_TARGET_WIDTH = SCREEN_WIDTH / 2;
        textLinesStartsEnds = new Vector();
        textLinesSpecialStartsEnds = new Vector();
        introTextLinesStartsEnds = new Vector();
    }
}
