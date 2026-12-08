package com.clearblue.svgstudio;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** SVG 语法手册的全部条目：标签、属性、路径命令、样式与进阶。 */
public final class SvgGuideData {
    private SvgGuideData() {}

    public static class Item {
        public final String tag;
        public final String nameZh, nameTw, nameEn;
        public final String descZh, descTw, descEn;
        public final String code;

        Item(String tag, String nz, String nt, String ne, String dz, String dt, String de, String code) {
            this.tag = tag;
            this.nameZh = nz;
            this.nameTw = nt;
            this.nameEn = ne;
            this.descZh = dz;
            this.descTw = dt;
            this.descEn = de;
            this.code = code;
        }

        public String name(Context c) {
            return L10n.t(c, nameZh, nameTw, nameEn);
        }

        public String desc(Context c) {
            return L10n.t(c, descZh, descTw, descEn);
        }
    }

    public static class Group {
        public final String titleZh, titleTw, titleEn;
        public final Item[] items;

        Group(String tz, String tt, String te, Item[] items) {
            this.titleZh = tz;
            this.titleTw = tt;
            this.titleEn = te;
            this.items = items;
        }

        public String title(Context c) {
            return L10n.t(c, titleZh, titleTw, titleEn);
        }
    }

    public static List<Group> groups() {
        List<Group> g = new ArrayList<Group>();
        g.add(new Group("基础结构", "基礎結構", "Basics", new Item[]{
                it("<svg>", "根容器", "根容器", "Root container",
                        "整份 SVG 的最外层。它告诉打开文件的应用：这是一张矢量图，画布从 0,0 开始。\n"
                                + "用法：本项目导出时会自动生成 svg 根节点和 viewBox，代码区一般只写里面的图形，不要再套一层。",
                        "整份 SVG 的最外層。它告訴開啟檔案的應用：這是一張向量圖，畫布從 0,0 開始。\n"
                                + "用法：本專案匯出時會自動生成 svg 根節點和 viewBox，程式碼區通常只寫裡面的圖形，不要再套一層。",
                        "The outermost element of an SVG document. It declares a vector canvas starting at 0,0.\n"
                                + "Usage: this project adds the svg root and viewBox on export, so the editor normally contains only the shapes.",
                        "<svg viewBox=\"0 0 800 600\" xmlns=\"http://www.w3.org/2000/svg\">\n"
                                + "  <circle cx=\"400\" cy=\"300\" r=\"120\" fill=\"#16B98C\"/>\n"
                                + "</svg>"),
                it("viewBox", "可视坐标", "可視座標", "View box",
                        "定义画布坐标范围。四个数字依次是左上角 x、左上角 y、宽、高。\n"
                                + "用法：本项目已按图片宽高自动设置，不需要手写；在代码里直接用图片坐标，例如 800×600 的图，底图右下角就是 800,600。",
                        "定義畫布座標範圍。四個數字依次是左上角 x、左上角 y、寬、高。\n"
                                + "用法：本專案已按圖片寬高自動設定，不需要手寫；在程式碼裡直接用圖片座標，例如 800×600 的圖，底圖右下角就是 800,600。",
                        "Sets the canvas coordinate range: left x, top y, width, height.\n"
                                + "Usage: the app already derives it from the image size. Use image coordinates directly; for an 800×600 image the bottom-right is 800,600.",
                        "viewBox=\"0 0 800 600\""),
                it("<g>", "分组", "分組", "Group",
                        "把几个图形装进一个组，统一改透明度、颜色或位置。组本身不会画出来。\n"
                                + "用法：把一组图形的开始写成 <g>，结束写成 </g>；组上的 opacity 会同时作用到里面的所有内容。",
                        "把幾個圖形裝進一個組，統一改透明度、顏色或位置。組本身不會畫出來。\n"
                                + "用法：把一組圖形的開始寫成 <g>，結束寫成 </g>；組上的 opacity 會同時作用到裡面的所有內容。",
                        "Wraps several shapes into one group so opacity, color or position can be changed together. The group itself is invisible.\n"
                                + "Usage: open with <g> and close with </g>; opacity on the group affects every child.",
                        "<g opacity=\"0.75\">\n"
                                + "  <circle cx=\"300\" cy=\"300\" r=\"90\" fill=\"#16B98C\"/>\n"
                                + "  <rect x=\"420\" y=\"220\" width=\"220\" height=\"160\" fill=\"#57DFB8\"/>\n"
                                + "</g>")
        }));

        g.add(new Group("基础图形", "基礎圖形", "Basic shapes", new Item[]{
                it("<circle>", "圆", "圓", "Circle",
                        "画一个圆。cx、cy 是圆心，r 是半径。\n"
                                + "用法：cx 取图片宽度的一半、cy 取高度的一半，就落在画布中心；fill 填内部颜色，stroke 画边框。",
                        "畫一個圓。cx、cy 是圓心，r 是半徑。\n"
                                + "用法：cx 取圖片寬度的一半、cy 取高度的一半，就落在畫布中心；fill 填內部顏色，stroke 畫邊框。",
                        "Draws a circle. cx/cy is the center and r is the radius.\n"
                                + "Usage: half the image width/height puts it in the middle; fill colors the inside and stroke draws the outline.",
                        "<circle cx=\"400\" cy=\"300\" r=\"120\" fill=\"#16B98C\"/>"),
                it("<ellipse>", "椭圆", "橢圓", "Ellipse",
                        "画椭圆。cx、cy 是中心，rx 是横向半径，ry 是纵向半径。\n"
                                + "用法：rx 比 ry 大就是横椭圆；rx 和 ry 相等时会变成圆。",
                        "畫橢圓。cx、cy 是中心，rx 是橫向半徑，ry 是縱向半徑。\n"
                                + "用法：rx 比 ry 大就是橫橢圓；rx 和 ry 相等時會變成圓。",
                        "Draws an ellipse. cx/cy is the center, rx is horizontal radius, ry is vertical radius.\n"
                                + "Usage: larger rx makes a wide ellipse; equal rx and ry makes a circle.",
                        "<ellipse cx=\"400\" cy=\"300\" rx=\"220\" ry=\"120\" fill=\"#57DFB8\"/>"),
                it("<rect>", "矩形", "矩形", "Rectangle",
                        "画矩形，x、y 是左上角，width、height 是宽高。\n"
                                + "用法：rx、ry 控制圆角；只写 rx 时四角一起变圆。省略 rx/ry 就是直角矩形。",
                        "畫矩形，x、y 是左上角，width、height 是寬高。\n"
                                + "用法：rx、ry 控制圓角；只寫 rx 時四角一起變圓。省略 rx/ry 就是直角矩形。",
                        "Draws a rectangle. x/y is the top-left corner; width/height set the size.\n"
                                + "Usage: rx/ry round the corners; rx alone rounds all four. Omit them for sharp corners.",
                        "<rect x=\"180\" y=\"180\" width=\"440\" height=\"240\" rx=\"36\" fill=\"#16B98C\"/>"),
                it("<line>", "直线", "直線", "Line",
                        "从 x1,y1 画一条直线到 x2,y2。\n"
                                + "用法：直线没有内部，必须写 stroke；stroke-width 是线宽，stroke-linecap=\"round\" 让两头变圆。",
                        "從 x1,y1 畫一條直線到 x2,y2。\n"
                                + "用法：直線沒有內部，必須寫 stroke；stroke-width 是線寬，stroke-linecap=\"round\" 讓兩頭變圓。",
                        "Draws a straight line from x1,y1 to x2,y2.\n"
                                + "Usage: lines have no interior, so stroke is required; stroke-width controls thickness and round caps soften the ends.",
                        "<line x1=\"120\" y1=\"480\" x2=\"680\" y2=\"180\" stroke=\"#16B98C\" stroke-width=\"12\" stroke-linecap=\"round\"/>"),
                it("<polyline>", "折线", "折線", "Polyline",
                        "把一串点按顺序连起来，不自动闭合。\n"
                                + "用法：points 里每两个数字是一对 x,y；适合画折线图、闪电、手写线。默认不填充，记得写 fill=\"none\"。",
                        "把一串點按順序連起來，不自動閉合。\n"
                                + "用法：points 裡每兩個數字是一對 x,y；適合畫折線圖、閃電、手寫線。預設不填充，記得寫 fill=\"none\"。",
                        "Connects a list of points in order without closing the shape.\n"
                                + "Usage: each x,y pair is one point; useful for charts, lightning or handwriting. Set fill=\"none\" unless you want a filled area.",
                        "<polyline points=\"120,420 280,220 440,360 600,160 720,300\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"10\"/>"),
                it("<polygon>", "多边形/星形", "多邊形/星形", "Polygon",
                        "把一串点连起来并自动闭合，内部可以填充。\n"
                                + "用法：星形就是把外点和内点交替排成一圈；本项目“星形”按钮会自动算好十个点。",
                        "把一串點連起來並自動閉合，內部可以填充。\n"
                                + "用法：星形就是把外點和內點交替排成一圈；本專案「星形」按鈕會自動算好十個點。",
                        "Connects points and closes the shape automatically, so it can be filled.\n"
                                + "Usage: a star alternates outer and inner points; the Star button computes all ten points for you.",
                        "<polygon points=\"400,120 445,255 590,255 475,340 520,480 400,395 280,480 325,340 210,255 355,255\" fill=\"#16B98C\"/>"),
                it("<path>", "路径", "路徑", "Path",
                        "最自由的一种图形：用一串命令画直线、曲线、圆弧，最后可以闭合。\n"
                                + "用法：d 里的 M 是起点，L 是直线，Q/C 是曲线，A 是圆弧，Z 是闭合。改坐标就能变形。",
                        "最自由的一種圖形：用一串命令畫直線、曲線、圓弧，最後可以閉合。\n"
                                + "用法：d 裡的 M 是起點，L 是直線，Q/C 是曲線，A 是圓弧，Z 是閉合。改座標就能變形。",
                        "The most flexible shape: a sequence of commands for lines, curves and arcs, optionally closed.\n"
                                + "Usage: M starts, L draws a line, Q/C bend, A draws an arc, Z closes. Change coordinates to reshape it.",
                        "<path d=\"M 160 480 Q 400 80 640 480 Z\" fill=\"#16B98C\"/>")
        }));

        g.add(new Group("路径与曲线", "路徑與曲線", "Paths & curves", new Item[]{
                it("M / L", "起点与直线", "起點與直線", "Move & line",
                        "M 把画笔移到某个点，L 从当前点画直线到下一个点。大写是绝对坐标，小写是相对坐标。\n"
                                + "用法：每段 path 都先用 M 指定起点；需要尖角折线时连续写 L。",
                        "M 把畫筆移到某個點，L 從目前點畫直線到下一個點。大寫是絕對座標，小寫是相對座標。\n"
                                + "用法：每段 path 都先用 M 指定起點；需要尖角折線時連續寫 L。",
                        "M moves the pen to a point; L draws a straight line from the current point to the next. Uppercase is absolute, lowercase relative.\n"
                                + "Usage: start every path with M, then chain L for sharp corners.",
                        "<path d=\"M 120 480 L 400 120 L 680 480\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("Q / T", "二次曲线", "二次曲線", "Quadratic curve",
                        "Q 用两个坐标画一条弯曲的线：第一个是控制点，第二个是终点。T 会沿用上一个控制点，再接一段平滑曲线。\n"
                                + "用法：想要“一个弯”就写 Q；连续波浪可以 Q 后面接 T。控制点离终点越远，弯得越大。",
                        "Q 用兩個座標畫一條彎曲的線：第一個是控制點，第二個是終點。T 會沿用上一個控制點，再接一段平滑曲線。\n"
                                + "用法：想要「一個彎」就寫 Q；連續波浪可以 Q 後面接 T。控制點離終點越遠，彎得越大。",
                        "Q draws a curve with a control point and an end point. T reuses the previous control point for a smooth continuation.\n"
                                + "Usage: Q for one bend; Q followed by T for a wave. A farther control point bends more.",
                        "<path d=\"M 120 460 Q 400 100 680 460\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("C / S", "三次曲线", "三次曲線", "Cubic curve",
                        "C 用三个坐标画曲线：两个控制点决定两端的弯曲方向，最后一个是终点。S 会自动接出平滑的后半段。\n"
                                + "用法：S 形、花瓣、飘带常用 C；想要更自由的弯曲就同时调两个控制点。",
                        "C 用三個座標畫曲線：兩個控制點決定兩端的彎曲方向，最後一個是終點。S 會自動接出平滑的後半段。\n"
                                + "用法：S 形、花瓣、飄帶常用 C；想要更自由的彎曲就同時調兩個控制點。",
                        "C draws a cubic curve with two control points and an end point; S continues smoothly.\n"
                                + "Usage: S-curves, petals and ribbons often use C; move both controls for more freedom.",
                        "<path d=\"M 120 460 C 260 100 540 100 680 460\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("A", "圆弧", "圓弧", "Arc",
                        "A 从当前点画一段椭圆弧到终点。参数依次是 rx、ry、旋转角、大弧标志、方向标志、终点 x、终点 y。\n"
                                + "用法：画半圆常用 rx=ry；large-arc-flag 取 0 画小弧、取 1 画大弧；sweep-flag 取 0/1 决定顺时针或逆时针。",
                        "A 從目前點畫一段橢圓弧到終點。參數依次是 rx、ry、旋轉角、大弧標誌、方向標誌、終點 x、終點 y。\n"
                                + "用法：畫半圓常用 rx=ry；large-arc-flag 取 0 畫小弧、取 1 畫大弧；sweep-flag 取 0/1 決定順時針或逆時針。",
                        "A draws an elliptical arc from the current point to an end point. Parameters: rx, ry, rotation, large-arc flag, sweep flag, end x, end y.\n"
                                + "Usage: equal rx/ry for a circle; large-arc 0/1 picks the small/large arc; sweep 0/1 picks direction.",
                        "<path d=\"M 200 460 A 200 200 0 0 1 600 460\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("Z", "闭合路径", "閉合路徑", "Close path",
                        "Z 把当前点连回这段路径的起点，形成封闭图形。\n"
                                + "用法：要填充颜色时通常要在最后写 Z；只画线、不需要封闭时可以省略。",
                        "Z 把目前點連回這段路徑的起點，形成封閉圖形。\n"
                                + "用法：要填充顏色時通常要在最後寫 Z；只畫線、不需要封閉時可以省略。",
                        "Z connects the current point back to the start of the path, closing the shape.\n"
                                + "Usage: add Z when you want a fill; omit it for an open line.",
                        "<path d=\"M 200 460 L 400 140 L 600 460 Z\" fill=\"#16B98C\"/>")
        }));

        g.add(new Group("填色与描边", "填色與描邊", "Fill & stroke", new Item[]{
                it("fill", "填充颜色", "填充顏色", "Fill",
                        "决定图形内部填什么颜色。可以写 #16B98C、red 这类颜色名、rgb(...)，也可以写 none 表示不填。\n"
                                + "用法：封闭图形默认就会填充；只想画轮廓时写 fill=\"none\"，再配合 stroke。",
                        "決定圖形內部填什麼顏色。可以寫 #16B98C、red 這類顏色名、rgb(...)，也可以寫 none 表示不填。\n"
                                + "用法：封閉圖形預設就會填充；只想畫輪廓時寫 fill=\"none\"，再配合 stroke。",
                        "Sets the interior color: hex, named colors, rgb(...), or none.\n"
                                + "Usage: closed shapes fill by default; use fill=\"none\" for outlines only.",
                        "<circle cx=\"400\" cy=\"300\" r=\"140\" fill=\"#16B98C\"/>\n"
                                + "<circle cx=\"400\" cy=\"300\" r=\"90\" fill=\"none\" stroke=\"#0C8A67\" stroke-width=\"8\"/>"),
                it("stroke", "描边颜色", "描邊顏色", "Stroke",
                        "决定图形边缘线的颜色。没有 stroke 就没有边线。\n"
                                + "用法：线条类图形必须写 stroke；封闭图形可以同时有 fill 和 stroke。",
                        "決定圖形邊緣線的顏色。沒有 stroke 就沒有邊線。\n"
                                + "用法：線條類圖形必須寫 stroke；封閉圖形可以同時有 fill 和 stroke。",
                        "Sets the outline color. Without stroke there is no outline.\n"
                                + "Usage: lines require stroke; closed shapes can use fill and stroke together.",
                        "<rect x=\"180\" y=\"180\" width=\"440\" height=\"240\" fill=\"#E4F6F0\" stroke=\"#16B98C\" stroke-width=\"10\"/>"),
                it("stroke-width", "线宽", "線寬", "Stroke width",
                        "描边线的粗细，单位与画布坐标一致。\n"
                                + "用法：图片宽 800 时，8–16 通常比较显眼；数值越大线越粗。线宽是向两边各扩一半。",
                        "描邊線的粗細，單位與畫布座標一致。\n"
                                + "用法：圖片寬 800 時，8–16 通常比較顯眼；數值越大線越粗。線寬是向兩邊各擴一半。",
                        "Thickness of the outline in canvas units.\n"
                                + "Usage: on an 800-wide image, 8–16 is usually visible; larger means thicker. Half extends inward and half outward.",
                        "<line x1=\"120\" y1=\"300\" x2=\"680\" y2=\"300\" stroke=\"#16B98C\" stroke-width=\"24\" stroke-linecap=\"round\"/>"),
                it("opacity", "整体透明度", "整體透明度", "Opacity",
                        "控制整个图形（填充和描边一起）的透明程度，0 完全透明，1 完全不透明。\n"
                                + "用法：想只让填充变淡，用 fill-opacity；想只让边线变淡，用 stroke-opacity。",
                        "控制整個圖形（填充和描邊一起）的透明程度，0 完全透明，1 完全不透明。\n"
                                + "用法：想只讓填充變淡，用 fill-opacity；想只讓邊線變淡，用 stroke-opacity。",
                        "Controls overall transparency for fill and stroke together: 0 invisible, 1 opaque.\n"
                                + "Usage: use fill-opacity or stroke-opacity to fade only one part.",
                        "<circle cx=\"400\" cy=\"300\" r=\"140\" fill=\"#16B98C\" opacity=\"0.45\"/>"),
                it("stroke-linecap", "线帽", "線帽", "Line cap",
                        "直线或曲线两头的形状：butt 平头、round 圆头、square 方头。\n"
                                + "用法：手绘感、圆润线条用 round；尖锐图标用 butt。stroke-linejoin 控制拐角，round 更柔和。",
                        "直線或曲線兩頭的形狀：butt 平頭、round 圓頭、square 方頭。\n"
                                + "用法：手繪感、圓潤線條用 round；尖銳圖標用 butt。stroke-linejoin 控制拐角，round 更柔和。",
                        "Shape of line ends: butt, round or square.\n"
                                + "Usage: round for a hand-drawn or soft look; butt for sharp icons. stroke-linejoin controls corners.",
                        "<path d=\"M 160 460 Q 400 100 640 460\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"16\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>"),
                it("transform", "变换", "變換", "Transform",
                        "在不改坐标的情况下移动、旋转、缩放一个图形或一组图形。\n"
                                + "用法：translate(dx dy) 移动，rotate(角度 cx cy) 绕某点旋转，scale(倍数) 缩放；可以连着写。",
                        "在不改座標的情況下移動、旋轉、縮放一個圖形或一組圖形。\n"
                                + "用法：translate(dx dy) 移動，rotate(角度 cx cy) 繞某點旋轉，scale(倍數) 縮放；可以連著寫。",
                        "Moves, rotates or scales a shape or group without editing its coordinates.\n"
                                + "Usage: translate(dx dy), rotate(angle cx cy), scale(factor); chain them in one transform.",
                        "<g transform=\"translate(40 20) rotate(12 400 300)\">\n"
                                + "  <rect x=\"260\" y=\"220\" width=\"280\" height=\"160\" fill=\"#16B98C\"/>\n"
                                + "</g>")
        }));

        g.add(new Group("文字与进阶", "文字與進階", "Text & advanced", new Item[]{
                it("<text>", "文字", "文字", "Text",
                        "在画布上写文字。x、y 是文字基线起点，font-size 是字号，fill 是文字颜色。\n"
                                + "用法：写中文、英文都可以；文字不会自动换行，需要多行时用多个 text 或 tspan。",
                        "在畫布上寫文字。x、y 是文字基線起點，font-size 是字號，fill 是文字顏色。\n"
                                + "用法：寫中文、英文都可以；文字不會自動換行，需要多行時用多個 text 或 tspan。",
                        "Draws text on the canvas. x/y is the baseline start, font-size sets size and fill sets color.\n"
                                + "Usage: Chinese and English both work; text does not wrap, so use several text elements or tspan for lines.",
                        "<text x=\"400\" y=\"300\" font-size=\"64\" text-anchor=\"middle\" fill=\"#16B98C\">SVG 工坊</text>"),
                it("text-anchor", "文字对齐", "文字對齊", "Text anchor",
                        "决定 x 坐标对齐文字的哪一端：start 左对齐、middle 居中、end 右对齐。\n"
                                + "用法：想把文字放在画布中心，x 写宽度一半，再加 text-anchor=\"middle\"。",
                        "決定 x 座標對齊文字的哪一端：start 左對齊、middle 居中、end 右對齊。\n"
                                + "用法：想把文字放在畫布中心，x 寫寬度一半，再加 text-anchor=\"middle\"。",
                        "Chooses which part of the text sits at x: start, middle or end.\n"
                                + "Usage: x at half the canvas width plus text-anchor=\"middle\" centers the text.",
                        "<text x=\"400\" y=\"520\" font-size=\"48\" text-anchor=\"middle\" fill=\"#0C8A67\">居中文字</text>"),
                it("<defs>", "定义区", "定義區", "Definitions",
                        "存放“只定义、不直接显示”的东西，例如渐变、裁剪路径、可复用图形。\n"
                                + "用法：defs 里的内容要靠 id 被别的图形引用；本身不会出现在画面上。",
                        "存放「只定義、不直接顯示」的東西，例如漸變、裁剪路徑、可重複使用圖形。\n"
                                + "用法：defs 裡的內容要靠 id 被別的圖形引用；本身不會出現在畫面上。",
                        "Holds definitions that are not drawn directly, such as gradients, clip paths and reusable shapes.\n"
                                + "Usage: content inside defs is referenced by id and does not appear on its own.",
                        "<defs>\n"
                                + "  <linearGradient id=\"mint\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\">\n"
                                + "    <stop offset=\"0\" stop-color=\"#16B98C\"/>\n"
                                + "    <stop offset=\"1\" stop-color=\"#57DFB8\"/>\n"
                                + "  </linearGradient>\n"
                                + "</defs>"),
                it("linearGradient", "线性渐变", "線性漸變", "Linear gradient",
                        "让颜色从一端平滑过渡到另一端。x1/y1 是起点，x2/y2 是终点，stop 是中途颜色。\n"
                                + "用法：先定义渐变并给 id，再在 fill 里写 url(#id)。offset 从 0 到 1 表示过渡位置。",
                        "讓顏色從一端平滑過渡到另一端。x1/y1 是起點，x2/y2 是終點，stop 是中途顏色。\n"
                                + "用法：先定義漸變並給 id，再在 fill 裡寫 url(#id)。offset 從 0 到 1 表示過渡位置。",
                        "Blends colors smoothly from one side to another. x1/y1 is the start, x2/y2 the end, stop defines colors.\n"
                                + "Usage: define the gradient with an id, then use fill=\"url(#id)\"; offset 0–1 positions the transition.",
                        "<defs>\n"
                                + "  <linearGradient id=\"mint\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\">\n"
                                + "    <stop offset=\"0\" stop-color=\"#16B98C\"/>\n"
                                + "    <stop offset=\"1\" stop-color=\"#57DFB8\"/>\n"
                                + "  </linearGradient>\n"
                                + "</defs>\n"
                                + "<rect x=\"120\" y=\"160\" width=\"560\" height=\"280\" rx=\"28\" fill=\"url(#mint)\"/>")
        }));
        g.add(new Group("路径命令全解", "路徑指令全解", "Path commands in depth", new Item[]{
                it("M / m", "起点 / 相对起点", "起點 / 相對起點", "Move",
                        "M 把画笔移到绝对坐标 x,y；m 以当前点为原点相对移动。一个 d 里可以写多个 M，用来开始互不相连的子路径。\n"
                                + "用法：每条路径都先用 M 定起点；M 后面直接跟成对数字时，按隐式 L 继续画线（本插件按 L 处理）。坐标之间用空格或逗号都可以。",
                        "M 把畫筆移到絕對座標 x,y；m 以目前點為原點相對移動。一個 d 裡可以寫多個 M，用來開始互不相連的子路徑。\n"
                                + "用法：每條路徑都先用 M 定起點；M 後面直接接成對數字時，按隱式 L 繼續畫線（本外掛按 L 處理）。座標之間用空格或逗號都可以。",
                        "M moves the pen to absolute x,y; m moves relative to the current point. Several M commands can start disconnected subpaths in one d.\n"
                                + "Usage: always start with M; coordinate pairs right after M act as an implicit L (this editor follows that rule). Spaces or commas both work.",
                        "<path d=\"M 100 430 L 300 140 M 380 430 L 580 140\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"10\"/>"),
                it("L / l", "直线 / 相对直线", "直線 / 相對直線", "Line to",
                        "L 从当前点画直线到绝对 x,y；l 的 x,y 相对当前点。可以连着写多组 x,y，每个点都接上一段，形成折线。\n"
                                + "用法：尖角轮廓、闪电、手写折线用 M 起步后连续 L；相对写法适合在已有形状后面继续延伸，不必重新算绝对坐标。",
                        "L 從目前點畫直線到絕對 x,y；l 的 x,y 相對目前點。可以連著寫多組 x,y，每個點都接上一段，形成折線。\n"
                                + "用法：尖角輪廓、閃電、手寫折線用 M 起步後連續 L；相對寫法適合在既有形狀後面繼續延伸，不必重算絕對座標。",
                        "L draws a straight line to absolute x,y; l is relative to the current point. Chain several x,y pairs to make a polyline.\n"
                                + "Usage: sharp outlines, lightning and handwriting use M then L; relative l extends an existing shape without recomputing absolutes.",
                        "<path d=\"M 90 460 L 250 190 L 410 460 l 120 -80 l 120 80\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"10\"/>"),
                it("H / V", "水平 / 垂直", "水平 / 垂直", "Horizontal / vertical",
                        "H 只给 x，画一条水平线；V 只给 y，画一条垂直线。大写是绝对坐标，小写 h/v 相对当前点。\n"
                                + "用法：矩形边、坐标轴、楼梯、网格常用；H 后面直接接 V 就能画直角。省略另一个坐标，代码更短，也不容易算错。",
                        "H 只給 x，畫一條水平線；V 只給 y，畫一條垂直線。大寫是絕對座標，小寫 h/v 相對目前點。\n"
                                + "用法：矩形邊、座標軸、樓梯、網格常用；H 後面直接接 V 就能畫直角。省略另一個座標，程式碼更短，也不容易算錯。",
                        "H takes only x and draws horizontally; V takes only y and draws vertically. Uppercase is absolute, lowercase h/v is relative.\n"
                                + "Usage: rectangle edges, axes, stairs and grids; chain H then V for a right angle with fewer numbers.",
                        "<path d=\"M 120 470 H 680 V 210 H 120 Z\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("C / c", "三次曲线", "三次曲線", "Cubic Bézier",
                        "C 需要 6 个数字：第一控制点、第二控制点、终点；c 的六个数字都相对当前点。控制点像磁铁，把曲线往自己方向拉，但曲线不一定经过控制点。\n"
                                + "用法：S 形、花瓣、头发、飘带用两段 C 拼接；控制点离端点越远，弯得越夸张。想要左右对称，两个控制点的 y 取同一高度。",
                        "C 需要 6 個數字：第一控制點、第二控制點、終點；c 的六個數字都相對目前點。控制點像磁鐵，把曲線往自己方向拉，但曲線不一定經過控制點。\n"
                                + "用法：S 形、花瓣、頭髮、飄帶用兩段 C 拼接；控制點離端點越遠，彎得越誇張。想要左右對稱，兩個控制點的 y 取同一高度。",
                        "C takes six numbers: first control, second control, end point; c makes all six relative. Controls pull the curve toward themselves, but the curve does not pass through them.\n"
                                + "Usage: S-curves, petals, hair and ribbons join two C segments; farther controls bend harder. Equal control y values make a symmetrical arch.",
                        "<path d=\"M 100 460 C 220 100 340 100 400 300 C 460 500 580 500 700 160\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("S / s", "平滑三次", "平滑三次", "Smooth cubic",
                        "S 只要 4 个数字：第二控制点、终点；第一控制点会自动取上一段控制点关于当前点的镜像。\n"
                                + "用法：前一段必须是 C 或 S 才会真正平滑；如果前面是 L、Q，S 会从当前点重新开始。适合连续花瓣、波浪、丝带。",
                        "S 只要 4 個數字：第二控制點、終點；第一控制點會自動取上一段控制點關於目前點的鏡像。\n"
                                + "用法：前一段必須是 C 或 S 才會真正平滑；如果前面是 L、Q，S 會從目前點重新開始。適合連續花瓣、波浪、絲帶。",
                        "S takes four numbers: second control and end point; the first control mirrors the previous control across the current point.\n"
                                + "Usage: the previous segment must be C or S for true smoothness; after L or Q it restarts at the current point. Good for petals, waves and ribbons.",
                        "<path d=\"M 100 440 C 180 140 300 140 380 300 S 600 480 700 180\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("Q / q", "二次曲线", "二次曲線", "Quadratic Bézier",
                        "Q 需要 4 个数字：控制点、终点；q 相对当前点。整段只有一个控制点，弯曲方向由它决定。\n"
                                + "用法：拱门、笑脸、叶片、单个弯钩用 Q 最省；控制点放在弧顶外侧，曲线就会向外鼓。",
                        "Q 需要 4 個數字：控制點、終點；q 相對目前點。整段只有一個控制點，彎曲方向由它決定。\n"
                                + "用法：拱門、笑臉、葉片、單個彎鉤用 Q 最省；控制點放在弧頂外側，曲線就會向外鼓。",
                        "Q takes four numbers: control and end point; q is relative. One control decides the whole bend.\n"
                                + "Usage: arches, smiles, leaves and single hooks; put the control outside the arc to bow it outward.",
                        "<path d=\"M 110 450 Q 400 90 690 450\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>"),
                it("T / t", "平滑二次", "平滑二次", "Smooth quadratic",
                        "T 只要终点 x,y；控制点由上一段 Q/T 的控制点镜像得到，曲线会自动接顺。\n"
                                + "用法：连续写 Q 再 T、T、T，可以快速画连续波浪；中间插入 L、C 或 M 会打断平滑，T 会退化成从当前点起弯。",
                        "T 只要終點 x,y；控制點由上一段 Q/T 的控制點鏡像得到，曲線會自動接順。\n"
                                + "用法：連續寫 Q 再 T、T、T，可以快速畫連續波浪；中間插入 L、C 或 M 會打斷平滑，T 會退化成從目前點起彎。",
                        "T needs only end x,y; the control mirrors the previous Q/T control, so the curve joins smoothly.\n"
                                + "Usage: chain Q then T, T, T for waves; inserting L, C or M breaks the smoothness and T restarts at the current point.",
                        "<path d=\"M 90 420 Q 200 180 310 420 T 530 420 T 750 420\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"10\"/>"),
                it("A / a", "圆弧 / 相对圆弧", "圓弧 / 相對圓弧", "Elliptical arc",
                        "A 需要 7 个参数：rx、ry、rotation、large-arc、sweep、终点 x、终点 y；a 的终点相对当前点。\n"
                                + "用法：rx/ry 是椭圆半径；rotation 旋转椭圆；large-arc 取 0 画小弧、1 画大弧；sweep 取 1 画屏幕上的顺时针弧、0 画逆时针。半圆可用 A r r 0 0 1 x y。",
                        "A 需要 7 個參數：rx、ry、rotation、large-arc、sweep、終點 x、終點 y；a 的終點相對目前點。\n"
                                + "用法：rx/ry 是橢圓半徑；rotation 旋轉橢圓；large-arc 取 0 畫小弧、1 畫大弧；sweep 取 1 畫螢幕上的順時針弧、0 畫逆時針。半圓可用 A r r 0 0 1 x y。",
                        "A takes seven values: rx, ry, rotation, large-arc, sweep, end x, end y; a makes the end point relative.\n"
                                + "Usage: rx/ry are radii, rotation tilts the ellipse, large-arc 0/1 picks the small/large arc, sweep 1/0 draws clockwise/counter-clockwise on screen. A semicircle is A r r 0 0 1 x y.",
                        "<path d=\"M 150 430 A 250 250 0 0 1 650 430\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"12\"/>\n"
                                + "<path d=\"M 150 430 A 250 250 0 1 0 650 430\" fill=\"none\" stroke=\"#0C8A67\" stroke-width=\"4\"/>"),
                it("Z / z", "闭合子路径", "閉合子路徑", "Close subpath",
                        "Z 把当前点连回最近一个 M 的起点并闭合；z 与 Z 等价。闭合后当前点回到起点，一个 d 里可以有多个闭合子路径。\n"
                                + "用法：需要填充时通常闭合；只画开放线条就不要 Z。画完一块再写 M，就能在同一段 d 里画第二个独立图形。",
                        "Z 把目前點連回最近一個 M 的起點並閉合；z 與 Z 等價。閉合後目前點回到起點，一個 d 裡可以有多個閉合子路徑。\n"
                                + "用法：需要填充時通常閉合；只畫開放線條就不要 Z。畫完一塊再寫 M，就能在同一段 d 裡畫第二個獨立圖形。",
                        "Z joins the current point back to the last M and closes it; z is identical. The pen returns to the start, and one d may contain several closed subpaths.\n"
                                + "Usage: close when filling; skip Z for open lines. Write M again to start a second independent shape in the same d.",
                        "<path d=\"M 100 450 L 300 150 L 500 450 Z M 570 450 L 680 230 L 790 450 Z\" fill=\"#16B98C\"/>"),
                it("fill-rule", "填充规则", "填充規則", "Fill rule",
                        "nonzero 是默认规则：按子路径的环绕方向判断内外；evenodd 是奇偶规则：射线穿过边界的次数为奇数才填。\n"
                                + "用法：甜甜圈、镂空字、双环用 evenodd；两个同向闭合子路径在 nonzero 下仍会填满，改成 evenodd 才会挖空中间。",
                        "nonzero 是預設規則：按子路徑的環繞方向判斷內外；evenodd 是奇偶規則：射線穿過邊界的次數為奇數才填。\n"
                                + "用法：甜甜圈、鏤空字、雙環用 evenodd；兩個同向閉合子路徑在 nonzero 下仍會填滿，改成 evenodd 才會挖空中間。",
                        "nonzero is the default: inside/outside follows subpath winding. evenodd counts crossings: fill only when the ray crosses an odd number of edges.\n"
                                + "Usage: donuts, cut-out letters and double rings use evenodd; two same-direction subpaths stay solid under nonzero and only punch a hole under evenodd.",
                        "<path d=\"M 400 120 L 560 300 L 400 480 L 240 300 Z M 400 210 L 480 300 L 400 390 L 320 300 Z\" fill=\"#16B98C\" fill-rule=\"evenodd\"/>")
        }));

        g.add(new Group("颜色、单位与描边", "顏色、單位與描邊", "Color, units & stroke", new Item[]{
                it("颜色写法", "颜色值", "顏色值", "Color values",
                        "SVG 颜色可以写 #16B98C 六位十六进制、#16B 三位缩写、#16B98C80 八位带透明度，也可以写 rgb(22 185 140)、rgba(22 185 140 0.6)、hsl(161 74% 40%) 或 red 这类颜色名。\n"
                                + "用法：设计稿给十六进制就直接用；需要半透明优先加八位十六进制或 rgba。currentColor 会取当前 color 属性的颜色，适合做主题色。",
                        "SVG 顏色可以寫 #16B98C 六位十六進位、#16B 三位縮寫、#16B98C80 八位帶透明度，也可以寫 rgb(22 185 140)、rgba(22 185 140 0.6)、hsl(161 74% 40%) 或 red 這類顏色名。\n"
                                + "用法：設計稿給十六進位就直接用；需要半透明優先加八位十六進位或 rgba。currentColor 會取目前 color 屬性的顏色，適合做主題色。",
                        "SVG colors accept six-digit hex #16B98C, three-digit #16B, eight-digit #16B98C80 with alpha, rgb(22 185 140), rgba(22 185 140 0.6), hsl(161 74% 40%) or names such as red.\n"
                                + "Usage: use the hex from the design; for transparency prefer eight-digit hex or rgba. currentColor reads the current color property, which suits theme colors.",
                        "<rect x=\"80\" y=\"150\" width=\"180\" height=\"120\" fill=\"#16B98C\"/>\n"
                                + "<rect x=\"300\" y=\"150\" width=\"180\" height=\"120\" fill=\"#16B980\"/>\n"
                                + "<rect x=\"520\" y=\"150\" width=\"180\" height=\"120\" fill=\"rgba(22,185,140,0.55)\"/>"),
                it("px / % / em", "长度单位", "長度單位", "Length units",
                        "不带单位时按用户坐标（与 viewBox 同一套数字）；px 在 SVG 里通常也等同用户单位；% 相对 viewBox 的宽或高；em 相对当前 font-size。\n"
                                + "用法：本项目直接写图片像素坐标最直观；做可缩放图标时可用 % 或 em。不要写 cm/mm 再期待屏幕物理尺寸，不同设备会解释成不同像素。",
                        "不帶單位時按使用者座標（與 viewBox 同一套數字）；px 在 SVG 裡通常也等同使用者單位；% 相對 viewBox 的寬或高；em 相對目前 font-size。\n"
                                + "用法：本專案直接寫圖片像素座標最直觀；做可縮放圖示時可用 % 或 em。不要寫 cm/mm 再期待螢幕物理尺寸，不同裝置會解釋成不同像素。",
                        "Unitless lengths are user units (the same numbers as the viewBox); px usually equals a user unit; % is relative to the viewBox width/height; em is relative to font-size.\n"
                                + "Usage: plain image-pixel coordinates are clearest here; % or em suit scalable icons. Avoid cm/mm when you expect physical screen size, because devices map them differently.",
                        "<rect x=\"10%\" y=\"20%\" width=\"40%\" height=\"30%\" fill=\"#16B98C\"/>\n"
                                + "<circle cx=\"50%\" cy=\"50%\" r=\"12%\" fill=\"none\" stroke=\"#0C8A67\" stroke-width=\"6\"/>"),
                it("stroke-dasharray", "虚线间隔", "虛線間隔", "Dash pattern",
                        "用一串数字交替表示“实线段、空白段”的长度。一个数字表示实空等长；两个数字是实、空；三个以上会循环。\n"
                                + "用法：虚线边框写 12 8；点线写 2 6；想让虚线动起来再配合 stroke-dashoffset 改起点偏移。数值按用户坐标计算，线宽不影响间隔。",
                        "用一串數字交替表示「實線段、空白段」的長度。一個數字表示實空等長；兩個數字是實、空；三個以上會循環。\n"
                                + "用法：虛線邊框寫 12 8；點線寫 2 6；想讓虛線動起來再配合 stroke-dashoffset 改起點偏移。數值按使用者座標計算，線寬不影響間隔。",
                        "A list alternating dash and gap lengths. One value means equal dash/gap; two values set dash then gap; more values repeat.\n"
                                + "Usage: 12 8 for dashed borders, 2 6 for dots; combine with stroke-dashoffset to shift the pattern. Lengths use user units and ignore stroke width.",
                        "<rect x=\"120\" y=\"180\" width=\"560\" height=\"240\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"8\" stroke-dasharray=\"28 14\" stroke-linejoin=\"round\"/>"),
                it("stroke-linejoin", "拐角样式", "拐角樣式", "Line join",
                        "多段线在拐角处的连接形状：miter 尖角、round 圆角、bevel 切角。miter 太尖时会被 miterlimit 截断。\n"
                                + "用法：图标轮廓用 round 更柔和；机械、建筑线条用 miter 保持锐利；折线很密时 miter 可能出现长尖刺，改 bevel 或调低 miterlimit。",
                        "多段線在拐角處的連接形狀：miter 尖角、round 圓角、bevel 切角。miter 太尖時會被 miterlimit 截斷。\n"
                                + "用法：圖示輪廓用 round 更柔和；機械、建築線條用 miter 保持銳利；折線很密時 miter 可能出現長尖刺，改 bevel 或調低 miterlimit。",
                        "How segments meet at a corner: miter (sharp), round, bevel (cut). Extremely sharp miters are clipped by miterlimit.\n"
                                + "Usage: round for soft icon outlines, miter for mechanical drawings; dense zigzags can produce spikes, so switch to bevel or lower miterlimit.",
                        "<path d=\"M 120 460 L 260 180 L 400 460 L 540 180 L 680 460\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"14\" stroke-linejoin=\"round\"/>"),
                it("fill-opacity", "填充透明度", "填充透明度", "Fill opacity",
                        "只让填充变透明，不影响描边；stroke-opacity 则只影响描边。整体 opacity 会同时影响填充和描边，并且会让重叠部分一起变淡。\n"
                                + "用法：半透明色块用 fill-opacity 或八位十六进制；需要描边保持清晰时不要用 opacity。",
                        "只讓填充變透明，不影響描邊；stroke-opacity 則只影響描邊。整體 opacity 會同時影響填充和描邊，並且會讓重疊部分一起變淡。\n"
                                + "用法：半透明色塊用 fill-opacity 或八位十六進位；需要描邊保持清晰時不要用 opacity。",
                        "Fades only the fill, leaving the stroke alone; stroke-opacity does the opposite. Overall opacity fades both and also flattens overlapping parts together.\n"
                                + "Usage: use fill-opacity or eight-digit hex for translucent blocks; avoid opacity when the outline must stay crisp.",
                        "<circle cx=\"300\" cy=\"300\" r=\"140\" fill=\"#16B98C\" fill-opacity=\"0.35\" stroke=\"#0C8A67\" stroke-width=\"10\"/>"),
                it("paint-order", "绘制顺序", "繪製順序", "Paint order",
                        "决定填充、描边、标记谁先画：默认先填后描，粗描边会吃掉图形边缘。paint-order=\"stroke fill\" 会先画描边再填内部，让外轮廓更干净。\n"
                                + "用法：文字转轮廓、细线图标、需要外扩描边时用 paint-order；不是所有旧浏览器都支持，导出前可在目标应用里确认。",
                        "決定填充、描邊、標記誰先畫：預設先填後描，粗描邊會吃掉圖形邊緣。paint-order=\"stroke fill\" 會先畫描邊再填內部，讓外輪廓更乾淨。\n"
                                + "用法：文字轉輪廓、細線圖示、需要外擴描邊時用 paint-order；不是所有舊瀏覽器都支援，匯出前可在目標應用裡確認。",
                        "Chooses whether fill, stroke or markers paint first. The default fills then strokes, so a thick stroke eats into the shape. paint-order=\"stroke fill\" paints the outline first and keeps the outer edge clean.\n"
                                + "Usage: outlined text, thin icons and expanded strokes; older viewers may ignore it, so check the target app before exporting.",
                        "<circle cx=\"400\" cy=\"300\" r=\"130\" fill=\"#16B98C\" stroke=\"#06201A\" stroke-width=\"26\" paint-order=\"stroke fill\"/>"),
                it("vector-effect", "非缩放描边", "非縮放描邊", "Non-scaling stroke",
                        "vector-effect=\"non-scaling-stroke\" 让线宽在缩放、旋转、transform 之后仍保持屏幕上的视觉粗细，不跟着图形一起放大缩小。\n"
                                + "用法：地图路线、图标描边、需要固定 1–2 px 细线的场景；只影响描边，填充仍按图形缩放。",
                        "vector-effect=\"non-scaling-stroke\" 讓線寬在縮放、旋轉、transform 之後仍保持螢幕上的視覺粗細，不跟著圖形一起放大縮小。\n"
                                + "用法：地圖路線、圖示描邊、需要固定 1–2 px 細線的場景；只影響描邊，填充仍按圖形縮放。",
                        "vector-effect=\"non-scaling-stroke\" keeps the stroke visually the same thickness after zoom, rotation or transform, instead of scaling with the shape.\n"
                                + "Usage: map routes, icon outlines and fixed 1–2 px hairlines; it affects only the stroke, while fills still scale.",
                        "<path d=\"M 120 300 H 680\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"3\" vector-effect=\"non-scaling-stroke\"/>"),
                it("radialGradient", "径向渐变", "徑向漸變", "Radial gradient",
                        "从一个中心向外辐射渐变。cx/cy 是中心，r 是半径，fx/fy 是焦点（颜色最亮的点），stop 定义每一圈的颜色。\n"
                                + "用法：先放在 defs 里并给 id，再 fill=\"url(#id)\"。gradientUnits=\"objectBoundingBox\" 用 0–1 相对图形，userSpaceOnUse 用画布绝对坐标；spreadMethod 可设 pad、reflect、repeat。",
                        "從一個中心向外輻射漸變。cx/cy 是中心，r 是半徑，fx/fy 是焦點（顏色最亮的點），stop 定義每一圈的顏色。\n"
                                + "用法：先放在 defs 裡並給 id，再 fill=\"url(#id)\"。gradientUnits=\"objectBoundingBox\" 用 0–1 相對圖形，userSpaceOnUse 用畫布絕對座標；spreadMethod 可設 pad、reflect、repeat。",
                        "Radiates color from a center. cx/cy is the center, r the radius, fx/fy the focal point (brightest spot), and stops define each ring.\n"
                                + "Usage: put it in defs with an id, then fill=\"url(#id)\". gradientUnits objectBoundingBox uses 0–1 of the shape, userSpaceOnUse uses canvas coordinates; spreadMethod can pad, reflect or repeat.",
                        "<defs>\n"
                                + "  <radialGradient id=\"glow\" cx=\"0.5\" cy=\"0.45\" r=\"0.65\" fx=\"0.5\" fy=\"0.35\">\n"
                                + "    <stop offset=\"0\" stop-color=\"#E9FFF7\"/>\n"
                                + "    <stop offset=\"0.55\" stop-color=\"#57DFB8\"/>\n"
                                  + "    <stop offset=\"1\" stop-color=\"#0C8A67\"/>\n"
                                + "  </radialGradient>\n"
                                + "</defs>\n"
                                + "<circle cx=\"400\" cy=\"300\" r=\"190\" fill=\"url(#glow)\"/>")
        }));

        g.add(new Group("进阶元素", "進階元素", "Advanced elements", new Item[]{
                it("<use>", "复用图形", "重複使用圖形", "Reuse",
                        "把别处定义好的图形再画一次，不复制原始代码。href 指向带 id 的 path、g 或 symbol，x/y 是额外偏移。\n"
                                + "用法：同一个图标重复排布时先定义一次，再用多个 use 摆位置；use 上只能覆盖部分表现属性，复杂改色最好改原定义。旧写法 xlink:href 仍被很多应用兼容。",
                        "把別處定義好的圖形再畫一次，不複製原始程式碼。href 指向帶 id 的 path、g 或 symbol，x/y 是額外偏移。\n"
                                + "用法：同一個圖示重複排布時先定義一次，再用多個 use 擺位置；use 上只能覆蓋部分表現屬性，複雜改色最好改原定義。舊寫法 xlink:href 仍被很多應用相容。",
                        "Draws a shape defined elsewhere again without copying its code. href points to a path, g or symbol with an id; x/y add an offset.\n"
                                + "Usage: define an icon once, then place several use elements. Only some presentation attributes can be overridden; for complex recoloring edit the definition. Legacy xlink:href is still widely accepted.",
                        "<defs>\n"
                                + "  <path id=\"leaf\" d=\"M 0 0 Q 60 -70 120 0 Q 60 70 0 0 Z\" fill=\"#16B98C\"/>\n"
                                + "</defs>\n"
                                + "<use href=\"#leaf\" x=\"120\" y=\"260\"/>\n"
                                + "<use href=\"#leaf\" x=\"320\" y=\"360\"/>\n"
                                + "<use href=\"#leaf\" x=\"520\" y=\"260\"/>"),
                it("<symbol>", "符号模板", "符號模板", "Symbol",
                        "可复用的“模板图形”，本身不会显示，只有被 use 引用时才画出来。symbol 可以带自己的 viewBox，让同一图形按不同尺寸摆放。\n"
                                + "用法：做图标库时把每个图标放一个 symbol，再按需用 use 缩放；preserveAspectRatio 控制模板在目标框里怎么对齐。",
                        "可重複使用的「模板圖形」，本身不會顯示，只有被 use 引用時才畫出來。symbol 可以帶自己的 viewBox，讓同一圖形按不同尺寸擺放。\n"
                                + "用法：做圖示庫時把每個圖示放一個 symbol，再按需用 use 縮放；preserveAspectRatio 控制模板在目標框裡怎麼對齊。",
                        "A reusable template that is not drawn until referenced by use. A symbol may carry its own viewBox so one design fits several sizes.\n"
                                + "Usage: build an icon set with one symbol per icon and scale through use; preserveAspectRatio controls how the template fits its box.",
                        "<symbol id=\"dot\" viewBox=\"0 0 100 100\" preserveAspectRatio=\"xMidYMid meet\">\n"
                                + "  <circle cx=\"50\" cy=\"50\" r=\"42\" fill=\"#16B98C\"/>\n"
                                + "</symbol>\n"
                                + "<use href=\"#dot\" x=\"120\" y=\"180\" width=\"160\" height=\"160\"/>"),
                it("<clipPath>", "裁剪", "裁剪", "Clip path",
                        "按一个图形的轮廓裁掉外面的内容，只保留落在轮廓里的部分。clipPath 里的图形只提供形状，不显示自己的颜色。\n"
                                + "用法：在目标图形写 clip-path=\"url(#id)\"。clipPathUnits=\"userSpaceOnUse\" 用画布坐标，objectBoundingBox 用 0–1 相对目标图形。裁剪边缘是硬的，需要羽化改用 mask。",
                        "按一個圖形的輪廓裁掉外面的內容，只保留落在輪廓裡的部分。clipPath 裡的圖形只提供形狀，不顯示自己的顏色。\n"
                                + "用法：在目標圖形寫 clip-path=\"url(#id)\"。clipPathUnits=\"userSpaceOnUse\" 用畫布座標，objectBoundingBox 用 0–1 相對目標圖形。裁剪邊緣是硬的，需要羽化改用 mask。",
                        "Cuts away everything outside a shape, keeping only what falls inside. Shapes inside clipPath only contribute geometry, not paint.\n"
                                + "Usage: add clip-path=\"url(#id)\" to the target. clipPathUnits userSpaceOnUse uses canvas coordinates, objectBoundingBox uses 0–1 of the target. Clip edges are hard; use a mask for soft edges.",
                        "<defs>\n"
                                + "  <clipPath id=\"round\">\n"
                                + "    <rect x=\"160\" y=\"160\" width=\"480\" height=\"280\" rx=\"40\"/>\n"
                                + "  </clipPath>\n"
                                + "</defs>\n"
                                + "<image href=\"your.png\" x=\"120\" y=\"120\" width=\"560\" height=\"360\" clip-path=\"url(#round)\"/>"),
                it("<mask>", "遮罩", "遮罩", "Mask",
                        "用一张灰度或透明度图决定哪些部分可见：白色/不透明显示，黑色/透明隐藏，灰色得到半透明。比 clipPath 多一层柔和过渡。\n"
                                + "用法：在目标图形写 mask=\"url(#id)\"。mask 里通常放渐变矩形或圆形；maskUnits 与 maskContentUnits 控制坐标基准，默认多按目标图形比例。",
                        "用一張灰階或透明度圖決定哪些部分可見：白色/不透明顯示，黑色/透明隱藏，灰色得到半透明。比 clipPath 多一層柔和過渡。\n"
                                + "用法：在目標圖形寫 mask=\"url(#id)\"。mask 裡通常放漸變矩形或圓形；maskUnits 與 maskContentUnits 控制座標基準，預設多按目標圖形比例。",
                        "A grayscale or alpha layer decides visibility: white/opaque shows, black/transparent hides, gray is partly visible. It adds soft transitions that clipPath cannot.\n"
                                + "Usage: apply mask=\"url(#id)\" to the target. Masks usually contain gradient rectangles or circles; maskUnits and maskContentUnits set the coordinate basis.",
                        "<defs>\n"
                                + "  <mask id=\"fade\">\n"
                                + "    <linearGradient id=\"fadeG\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"0\">\n"
                                + "      <stop offset=\"0\" stop-color=\"#FFFFFF\"/>\n"
                                + "      <stop offset=\"1\" stop-color=\"#000000\"/>\n"
                                + "    </linearGradient>\n"
                                + "    <rect x=\"120\" y=\"140\" width=\"560\" height=\"320\" fill=\"url(#fadeG)\"/>\n"
                                + "  </mask>\n"
                                + "</defs>\n"
                                + "<rect x=\"120\" y=\"140\" width=\"560\" height=\"320\" fill=\"#16B98C\" mask=\"url(#fade)\"/>"),
                it("<pattern>", "图案填充", "圖案填充", "Pattern",
                        "把一小块图形当作瓷砖，重复铺满目标图形内部。width/height 是单块瓷砖尺寸，patternUnits 控制按用户坐标还是按目标图形比例。\n"
                                + "用法：网格、斜纹、圆点、棋盘格用 pattern；先定义 id，再 fill=\"url(#id)\"。patternTransform 可以旋转或斜切瓷砖，制造斜纹。",
                        "把一小塊圖形當作瓷磚，重複鋪滿目標圖形內部。width/height 是單塊瓷磚尺寸，patternUnits 控制按使用者座標還是按目標圖形比例。\n"
                                + "用法：網格、斜紋、圓點、棋盤格用 pattern；先定義 id，再 fill=\"url(#id)\"。patternTransform 可以旋轉或斜切瓷磚，製造斜紋。",
                        "Repeats a small tile across a shape. width/height set one tile; patternUnits chooses user coordinates or object-relative units.\n"
                                + "Usage: grids, stripes, dots and checks; define an id then fill=\"url(#id)\". patternTransform rotates or skews tiles for diagonal stripes.",
                        "<defs>\n"
                                + "  <pattern id=\"dots\" width=\"36\" height=\"36\" patternUnits=\"userSpaceOnUse\">\n"
                                + "    <rect width=\"36\" height=\"36\" fill=\"#E4F6F0\"/>\n"
                                + "    <circle cx=\"18\" cy=\"18\" r=\"10\" fill=\"#16B98C\"/>\n"
                                + "  </pattern>\n"
                                + "</defs>\n"
                                + "<rect x=\"150\" y=\"170\" width=\"500\" height=\"260\" rx=\"24\" fill=\"url(#dots)\"/>"),
                it("<image>", "位图", "點陣圖", "Raster image",
                        "把 PNG/JPEG/WebP 放进 SVG。href 可以是 data URI 或可访问的网址，x/y/width/height 决定位置和大小。\n"
                                + "用法：本插件导出“带原图”时就是把你导入的图片转成 data URI 放进 image；透明背景图也能保留 alpha。远处网址可能因权限或离线打不开。",
                        "把 PNG/JPEG/WebP 放進 SVG。href 可以是 data URI 或可存取的網址，x/y/width/height 決定位置和大小。\n"
                                + "用法：本外掛匯出「帶原圖」時就是把你匯入的圖片轉成 data URI 放進 image；透明背景圖也能保留 alpha。遠處網址可能因權限或離線打不開。",
                        "Places a PNG/JPEG/WebP inside SVG. href may be a data URI or a reachable URL; x/y/width/height place and size it.\n"
                                + "Usage: exporting with the original image converts your imported bitmap into a data URI image; alpha in transparent PNGs is kept. Remote URLs may fail offline or under strict permissions.",
                        "<image href=\"data:image/png;base64,...\" x=\"120\" y=\"150\" width=\"560\" height=\"300\" preserveAspectRatio=\"xMidYMid meet\" opacity=\"0.9\"/>"),
                it("<marker>", "箭头标记", "箭頭標記", "Marker",
                        "沿路径端点或拐角放置的小图形，常用来做箭头、圆点、刻度。refX/refY 指定标记的哪个点对准路径点，orient=\"auto\" 让箭头跟着切线转向。\n"
                                + "用法：在 path/line 上写 marker-start、marker-mid、marker-end；markerUnits=\"strokeWidth\" 让箭头随线宽缩放，userSpaceOnUse 则用绝对尺寸。",
                        "沿路徑端點或拐角放置的小圖形，常用來做箭頭、圓點、刻度。refX/refY 指定標記的哪個點對準路徑點，orient=\"auto\" 讓箭頭跟著切線轉向。\n"
                                + "用法：在 path/line 上寫 marker-start、marker-mid、marker-end；markerUnits=\"strokeWidth\" 讓箭頭隨線寬縮放，userSpaceOnUse 則用絕對尺寸。",
                        "A small shape placed at path ends or vertices, commonly arrows, dots and ticks. refX/refY align a point of the marker to the path; orient=\"auto\" turns it along the tangent.\n"
                                + "Usage: marker-start, marker-mid and marker-end on path/line; markerUnits strokeWidth scales with the stroke, userSpaceOnUse keeps absolute size.",
                        "<defs>\n"
                                + "  <marker id=\"arrow\" viewBox=\"0 0 20 20\" refX=\"18\" refY=\"10\" markerWidth=\"16\" markerHeight=\"16\" orient=\"auto\">\n"
                                + "    <path d=\"M 2 2 L 18 10 L 2 18 Z\" fill=\"#16B98C\"/>\n"
                                + "  </marker>\n"
                                + "</defs>\n"
                                + "<path d=\"M 120 430 C 300 120 500 520 680 200\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"10\" marker-end=\"url(#arrow)\"/>"),
                it("<filter>", "滤镜", "濾鏡", "Filter",
                        "在图形背后做像素级效果，例如高斯模糊、投影、发光。滤镜由若干个 fe 开头的原语组成，再通过 filter=\"url(#id)\" 应用到图形。\n"
                                + "用法：模糊用 feGaussianBlur stdDeviation；投影用 feDropShadow dx dy 模糊度 颜色。滤镜区域默认会裁掉边缘，必要时给 filter 加大 x/y/width/height。",
                        "在圖形背後做像素級效果，例如高斯模糊、投影、發光。濾鏡由若干個 fe 開頭的原語組成，再透過 filter=\"url(#id)\" 套用到圖形。\n"
                                + "用法：模糊用 feGaussianBlur stdDeviation；投影用 feDropShadow dx dy 模糊度 顏色。濾鏡區域預設會裁掉邊緣，必要時給 filter 加大 x/y/width/height。",
                        "Applies pixel effects such as Gaussian blur, drop shadow or glow. A filter chains fe primitives and is attached with filter=\"url(#id)\".\n"
                                + "Usage: feGaussianBlur stdDeviation for blur; feDropShadow dx dy blur color for shadows. The filter region clips edges by default, so enlarge filter x/y/width/height when needed.",
                        "<defs>\n"
                                + "  <filter id=\"soft\" x=\"-20%\" y=\"-20%\" width=\"140%\" height=\"140%\">\n"
                                + "    <feGaussianBlur stdDeviation=\"18\"/>\n"
                                + "  </filter>\n"
                                + "</defs>\n"
                                + "<circle cx=\"400\" cy=\"300\" r=\"130\" fill=\"#16B98C\" filter=\"url(#soft)\"/>")
        }));

        g.add(new Group("常见图形配方", "常見圖形配方", "Shape recipes", new Item[]{
                it("heart", "心形", "心形", "Heart",
                        "用两段三次曲线拼成左右对称的心。关键是把两个控制点抬到上方、终点落在底尖，再把两边收圆。\n"
                                + "用法：改 d 里的四个角点就能调胖瘦；把 fill 换掉、加 stroke 就能做描边心；底尖想更尖就把底点向下拉。",
                        "用兩段三次曲線拼成左右對稱的心。關鍵是把兩個控制點抬到上方、終點落在底尖，再把兩邊收圓。\n"
                                + "用法：改 d 裡的四個角點就能調胖瘦；把 fill 換掉、加 stroke 就能做描邊心；底尖想更尖就把底點向下拉。",
                        "Two cubic segments make a symmetrical heart. Lift the controls upward, end at the bottom tip, then round the sides.\n"
                                + "Usage: move the four corner points to adjust width; change fill or add stroke for an outlined heart; pull the bottom point lower for a sharper tip.",
                        "<path d=\"M 400 480 C 250 360 180 240 260 170 C 320 120 380 160 400 220 C 420 160 480 120 540 170 C 620 240 550 360 400 480 Z\" fill=\"#16B98C\"/>"),
                it("ring", "圆环 / 甜甜圈", "圓環 / 甜甜圈", "Ring / donut",
                        "两个同心圆叠在一起，或者一个 d 里写外圈和内圈两个子路径，再用 fill-rule=\"evenodd\" 挖空中间。\n"
                                + "用法：两个圆做法最简单，但内圈要涂成背景色；真正透明镂空用 evenodd path，换背景也不会露馅。",
                        "兩個同心圓疊在一起，或者一個 d 裡寫外圈和內圈兩個子路徑，再用 fill-rule=\"evenodd\" 挖空中間。\n"
                                + "用法：兩個圓做法最簡單，但內圈要塗成背景色；真正透明鏤空用 evenodd path，換背景也不會露餡。",
                        "Stack two concentric circles, or write outer and inner subpaths in one d and use fill-rule=\"evenodd\" to punch a hole.\n"
                                + "Usage: two circles are simplest but require painting the inner one with the background color; an evenodd path is truly transparent on any background.",
                        "<path d=\"M 400 140 C 540 140 640 240 640 300 C 640 360 540 460 400 460 C 260 460 160 360 160 300 C 160 240 260 140 400 140 Z M 400 230 C 450 230 500 265 500 300 C 500 335 450 370 400 370 C 350 370 300 335 300 300 C 300 265 350 230 400 230 Z\" fill=\"#16B98C\" fill-rule=\"evenodd\"/>"),
                it("arrow", "箭头", "箭頭", "Arrow",
                        "用 polygon 六个点画一个实心箭头：左端两个点构成尾翼，中间两个点收腰，右端一个尖。\n"
                                + "用法：箭头指向右时按 x 从小到大排；要指向其他方向就整体旋转或交换坐标。加 stroke 可做描边箭头。",
                        "用 polygon 六個點畫一個實心箭頭：左端兩個點構成尾翼，中間兩個點收腰，右端一個尖。\n"
                                + "用法：箭頭指向右時按 x 從小到大排；要指向其他方向就整體旋轉或交換座標。加 stroke 可做描邊箭頭。",
                        "A six-point polygon makes a solid arrow: two tail corners, two waist points and one tip.\n"
                                + "Usage: order x values for a right-pointing arrow; rotate or swap coordinates for other directions. Add stroke for an outlined arrow.",
                        "<polygon points=\"120,260 120,340 480,340 480,400 680,300 480,200 480,260\" fill=\"#16B98C\"/>"),
                it("bubble", "对话气泡", "對話氣泡", "Speech bubble",
                        "一个圆角矩形加一个小三角尾巴就是对话气泡。矩形用 rect，尾巴用 polygon，两者同色叠在一起。\n"
                                + "用法：尾巴放左下或右下；文字放中间，text-anchor=\"middle\" 居中。想更像漫画，把矩形改大、尾巴加圆角。",
                        "一個圓角矩形加一個小三角尾巴就是對話氣泡。矩形用 rect，尾巴用 polygon，兩者同色疊在一起。\n"
                                + "用法：尾巴放左下或右下；文字放中間，text-anchor=\"middle\" 居中。想更像漫畫，把矩形改大、尾巴加圓角。",
                        "A rounded rectangle plus a small triangular tail makes a speech bubble. Use rect for the body and polygon for the tail, filled with the same color.\n"
                                + "Usage: put the tail at the lower left or right; center text with text-anchor=\"middle\". Enlarge the body or round the tail for a comic look.",
                        "<rect x=\"150\" y=\"140\" width=\"500\" height=\"260\" rx=\"42\" fill=\"#16B98C\"/>\n"
                                + "<polygon points=\"240,390 330,390 250,480\" fill=\"#16B98C\"/>\n"
                                + "<text x=\"400\" y=\"300\" font-size=\"54\" text-anchor=\"middle\" fill=\"#06201A\">Hello</text>"),
                it("pin", "定位针", "定位針", "Map pin",
                        "上面一个圆、下面收成尖角，就是地图定位针。用 path 画外轮廓，再叠一个小圆做内芯。\n"
                                + "用法：外轮廓由顶部圆弧、两侧斜线和底部尖点组成；内芯圆用浅色或透明。针尖对准实际地点，图标整体向上偏移。",
                        "上面一個圓、下面收成尖角，就是地圖定位針。用 path 畫外輪廓，再疊一個小圓做內芯。\n"
                                + "用法：外輪廓由頂部圓弧、兩側斜線和底部尖點組成；內芯圓用淺色或透明。針尖對準實際地點，圖示整體向上偏移。",
                        "A round top with a pointed bottom forms a map pin. Draw the outline with path and overlay a small inner circle.\n"
                                + "Usage: the outline combines a top arc, two slanted sides and a bottom tip; the inner circle can be light or transparent. The tip marks the real location, so the icon sits above it.",
                        "<path d=\"M 400 260 C 330 260 280 310 280 370 C 280 450 400 540 400 540 C 400 540 520 450 520 370 C 520 310 470 260 400 260 Z\" fill=\"#16B98C\"/>\n"
                                + "<circle cx=\"400\" cy=\"365\" r=\"42\" fill=\"#E9FFF7\"/>"),
                it("wave", "波浪", "波浪", "Wave",
                        "连续 Q/T 或连续 C/S 可以画平滑波浪。每段的控制点上下交替，曲线就会一上一下。\n"
                                + "用法：波浪要贴底时把控制点抬高、终点压低；多条波浪叠在一起可用不同 opacity 做水纹。需要闭合填充就在末尾加 Z。",
                        "連續 Q/T 或連續 C/S 可以畫平滑波浪。每段的控制點上下交替，曲線就會一上一下。\n"
                                + "用法：波浪要貼底時把控制點抬高、終點壓低；多條波浪疊在一起可用不同 opacity 做水紋。需要閉合填充就在末尾加 Z。",
                        "Chain Q/T or C/S to draw smooth waves. Alternating control heights make the curve rise and fall.\n"
                                + "Usage: lift controls and lower endpoints to keep the wave near the bottom; stack waves with different opacity for water lines. Add Z when you need a closed fill.",
                        "<path d=\"M 80 380 Q 180 230 280 380 T 480 380 T 680 380 T 880 380\" fill=\"none\" stroke=\"#16B98C\" stroke-width=\"14\"/>")
        }));

        g.add(new Group("文字与兼容", "文字與相容", "Text & compatibility", new Item[]{
                it("font-family", "字体与字重", "字體與字重", "Font family & weight",
                        "font-family 按顺序列字体，找不到就用下一个；font-weight 用 400 常规、700 粗体，或用 normal/bold。\n"
                                + "用法：Android 上可用的中文字体有限，建议写 sans-serif、serif、monospace 这类通用族；自定义字体要先确保目标设备有，或改用路径描边。",
                        "font-family 按順序列字體，找不到就用下一個；font-weight 用 400 常規、700 粗體，或用 normal/bold。\n"
                                + "用法：Android 上可用的中文字體有限，建議寫 sans-serif、serif、monospace 這類通用族；自訂字體要先確保目標裝置有，或改用路徑描邊。",
                        "font-family lists fallbacks in order; font-weight uses 400 regular, 700 bold, or normal/bold.\n"
                                + "Usage: Android has limited Chinese fonts, so prefer generic families such as sans-serif, serif or monospace; ensure a custom font exists on the target device, or convert text to paths.",
                        "<text x=\"400\" y=\"260\" font-family=\"sans-serif\" font-weight=\"700\" font-size=\"58\" text-anchor=\"middle\" fill=\"#16B98C\">Bold 粗体</text>"),
                it("<tspan>", "文字分段", "文字分段", "Text span",
                        "在一个 text 里给部分文字换颜色、字号或位置。x/y 可以重置基线，dx/dy 做相对偏移，适合多行和上标。\n"
                                + "用法：多行文字给每个 tspan 设不同 dy，例如 dy=\"70\"；同一行局部换色只写 fill，不要改 x/y。tspan 必须放在 text 里面。",
                        "在一個 text 裡給部分文字換顏色、字號或位置。x/y 可以重置基線，dx/dy 做相對偏移，適合多行和上標。\n"
                                + "用法：多行文字給每個 tspan 設不同 dy，例如 dy=\"70\"；同一行局部換色只寫 fill，不要改 x/y。tspan 必須放在 text 裡面。",
                        "Styles part of a text with another color, size or position. x/y reset the baseline; dx/dy shift relative, useful for lines and superscripts.\n"
                                + "Usage: give each tspan a different dy for multiple lines, e.g. dy=\"70\"; for inline color changes only set fill. tspan must live inside text.",
                        "<text x=\"400\" y=\"240\" font-size=\"52\" text-anchor=\"middle\" fill=\"#0C8A67\">SVG\n"
                                + "  <tspan x=\"400\" dy=\"70\" fill=\"#16B98C\">工坊</tspan>\n"
                                + "  <tspan x=\"400\" dy=\"70\" font-size=\"34\" fill=\"#57DFB8\">MINT STUDIO</tspan>\n"
                                + "</text>"),
                it("preserveAspectRatio", "等比适配", "等比適配", "Aspect ratio",
                        "当图形比例和目标框比例不一致时，决定怎么缩放和对齐。xMidYMid meet 是默认：完整显示、居中、留边；slice 会填满目标框但裁掉超出部分。\n"
                                + "用法：导出图标、把 symbol/viewBox 放进不同宽高框时用；需要铺满卡片就用 slice，需要完整不裁就用 meet。",
                        "當圖形比例和目標框比例不一致時，決定怎麼縮放和對齊。xMidYMid meet 是預設：完整顯示、居中、留邊；slice 會填滿目標框但裁掉超出部分。\n"
                                + "用法：匯出圖示、把 symbol/viewBox 放進不同寬高框時用；需要鋪滿卡片就用 slice，需要完整不裁就用 meet。",
                        "Decides scaling and alignment when the artwork ratio differs from its box. xMidYMid meet is the default: show everything, centered, with margins; slice fills the box and crops overflow.\n"
                                + "Usage: exporting icons or fitting a symbol/viewBox into another box; slice to fill a card, meet to keep everything uncropped.",
                        "<svg viewBox=\"0 0 800 600\" preserveAspectRatio=\"xMidYMid meet\">\n"
                                + "  <rect x=\"0\" y=\"0\" width=\"800\" height=\"600\" fill=\"#E9FFF7\"/>\n"
                                + "</svg>"),
                it("xmlns / 转义", "命名空间与转义", "命名空間與轉義", "Namespace & escaping",
                        "独立 SVG 文件通常要写 xmlns=\"http://www.w3.org/2000/svg\"；用旧版 xlink 还要声明 xmlns:xlink。文字里的 <、>、& 要写成 &lt;、&gt;、&amp;。\n"
                                + "用法：本项目导出的文件已自动带命名空间，代码区一般不用重复写。属性值里的双引号用单引号包住，或写成 &quot;；注释不能包含 --。",
                        "獨立 SVG 檔案通常要寫 xmlns=\"http://www.w3.org/2000/svg\"；用舊版 xlink 還要宣告 xmlns:xlink。文字裡的 <、>、& 要寫成 &lt;、&gt;、&amp;。\n"
                                + "用法：本專案匯出的檔案已自動帶命名空間，程式碼區通常不用重複寫。屬性值裡的雙引號用單引號包住，或寫成 &quot;；註解不能包含 --。",
                        "Standalone SVG usually declares xmlns=\"http://www.w3.org/2000/svg\"; legacy xlink also needs xmlns:xlink. Literal <, > and & in text must be written as &lt;, &gt; and &amp;.\n"
                                + "Usage: this project adds the namespace on export, so the editor normally omits it. Wrap quotes in single quotes or use &quot;; comments cannot contain --.",
                        "<text x=\"400\" y=\"300\" font-size=\"44\" text-anchor=\"middle\" fill=\"#16B98C\">A &amp; B &lt; 3</text>\n"
                                + "<!-- 注释里不能出现两个连字符 -->")
        }));

        return g;
    }

    private static Item it(String tag, String nz, String nt, String ne,
                           String dz, String dt, String de, String code) {
        return new Item(tag, nz, nt, ne, dz, dt, de, code);
    }
}
