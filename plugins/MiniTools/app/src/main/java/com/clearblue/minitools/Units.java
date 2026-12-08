package com.clearblue.minitools;

import java.util.Locale;

/**
 * 单位换算：每类量给出「系数 + 偏移 → 基准单位」，再按任意两个单位两两生成工具。
 * 一共 872 个独立工具，每个都有自己的一对单位。
 */
final class Units {

    private Units() {}

    /** {系数, 偏移, 中文, 繁体, 英文} */
    private static final String[][] LEN = {
            {"1", "0", "米", "公尺", "Metre"},
            {"0.001", "0", "毫米", "毫米", "Millimetre"},
            {"0.01", "0", "厘米", "公分", "Centimetre"},
            {"1000", "0", "千米", "公里", "Kilometre"},
            {"0.0254", "0", "英寸", "英吋", "Inch"},
            {"0.3048", "0", "英尺", "英尺", "Foot"},
            {"0.9144", "0", "码", "碼", "Yard"},
            {"1609.344", "0", "英里", "英里", "Mile"},
            {"1852", "0", "海里", "海里", "Nautical mile"},
            {"500", "0", "里", "里", "Li"},
            {"0.333333333333", "0", "市尺", "市尺", "Chi"},
            {"0.0333333333333", "0", "市寸", "市寸", "Cun"},
            {"0.000001", "0", "微米", "微米", "Micrometre"},
            {"0.000000001", "0", "纳米", "奈米", "Nanometre"},
            {"0.0000000001", "0", "埃", "埃", "Angstrom"},
            {"9.4607304725808e15", "0", "光年", "光年", "Light year"},
            {"149597870700", "0", "天文单位", "天文單位", "Astronomical unit"},
            {"3.0856775814913673e16", "0", "秒差距", "秒差距", "Parsec"},
            {"201.168", "0", "弗隆", "弗隆", "Furlong"},
            {"1.8288", "0", "英寻", "英噚", "Fathom"},
            {"5.0292", "0", "杆", "桿", "Rod"},
            {"20.1168", "0", "链", "鏈", "Chain"},
            {"4828.032", "0", "里格", "里格", "League"},
            {"0.1016", "0", "手", "手", "Hand"},
            {"0.0000254", "0", "密尔", "密爾", "Mil"},

            {"0.000000000001", "0", "皮米", "皮米", "Picometre"},
            {"0.30303030303", "0", "台尺", "台尺", "Taiwanese chi"},
            {"3927.27272727", "0", "日里", "日里", "Japanese ri"},
            {"299792458", "0", "光秒", "光秒", "Light second"},
            {"6371000", "0", "地球半径", "地球半徑", "Earth radius"},
            {"0.0000000254", "0", "微英寸", "微英吋", "Microinch"},
            {"0.32", "0", "营造尺", "營造尺", "Yingzao chi"},
    };

    private static final String[][] MASS = {
            {"1", "0", "千克", "公斤", "Kilogram"},
            {"0.001", "0", "克", "公克", "Gram"},
            {"0.000001", "0", "毫克", "毫克", "Milligram"},
            {"1000", "0", "吨", "公噸", "Tonne"},
            {"0.5", "0", "市斤", "市斤", "Jin"},
            {"0.05", "0", "市两", "市兩", "Liang"},
            {"0.45359237", "0", "磅", "磅", "Pound"},
            {"0.028349523125", "0", "盎司", "盎司", "Ounce"},
            {"6.35029318", "0", "英石", "英石", "Stone"},
            {"0.0002", "0", "克拉", "克拉", "Carat"},
            {"0.000000001", "0", "微克", "微克", "Microgram"},
            {"907.18474", "0", "美吨", "美噸", "US ton"},
            {"1016.0469088", "0", "英吨", "英噸", "Imperial ton"},
            {"45.359237", "0", "美担", "美擔", "US hundredweight"},
            {"50.80234544", "0", "英担", "英擔", "Imperial hundredweight"},
            {"0.0017718451953125", "0", "打兰", "打蘭", "Dram"},
            {"0.00006479891", "0", "格令", "格令", "Grain"},
            {"0.0311034768", "0", "金衡盎司", "金衡盎司", "Troy ounce"},

            {"100", "0", "公担", "公擔", "Quintal"},
            {"0.00155517384", "0", "英钱", "英錢", "Pennyweight"},
    };

    private static final String[][] AREA = {
            {"1", "0", "平方米", "平方公尺", "Square metre"},
            {"0.0001", "0", "平方厘米", "平方公分", "Square centimetre"},
            {"1000000", "0", "平方千米", "平方公里", "Square kilometre"},
            {"10000", "0", "公顷", "公頃", "Hectare"},
            {"666.666666667", "0", "亩", "畝", "Mu"},
            {"0.09290304", "0", "平方英尺", "平方英尺", "Square foot"},
            {"0.00064516", "0", "平方英寸", "平方英吋", "Square inch"},
            {"0.83612736", "0", "平方码", "平方碼", "Square yard"},
            {"4046.8564224", "0", "英亩", "英畝", "Acre"},
            {"66666.6666667", "0", "顷", "頃", "Qing"},
            {"0.000001", "0", "平方毫米", "平方公釐", "Square millimetre"},
            {"2589988.110336", "0", "平方英里", "平方英里", "Square mile"},
            {"25.29285264", "0", "平方杆", "平方桿", "Square rod"},
            {"0.0000000005067074790974977", "0", "圆密尔", "圓密爾", "Circular mil"},
            {"9699.17", "0", "甲", "甲", "Taiwanese chia"},
            {"0.0001", "0", "平方分米", "平方公寸", "Square decimetre"},

            {"100", "0", "公亩", "公畝", "Are"},
            {"0.000000000000000001", "0", "平方纳米", "平方奈米", "Square nanometre"},
    };

    private static final String[][] VOL = {
            {"1", "0", "升", "公升", "Litre"},
            {"0.001", "0", "毫升", "毫升", "Millilitre"},
            {"1000", "0", "立方米", "立方公尺", "Cubic metre"},
            {"0.001", "0", "立方厘米", "立方公分", "Cubic centimetre"},
            {"3.785411784", "0", "美制加仑", "美制加侖", "US gallon"},
            {"4.54609", "0", "英制加仑", "英制加侖", "Imperial gallon"},
            {"0.946352946", "0", "美制夸脱", "美制夸脫", "US quart"},
            {"0.473176473", "0", "美制品脱", "美制品脫", "US pint"},
            {"0.2365882365", "0", "美制杯", "美制杯", "US cup"},
            {"0.0295735295625", "0", "美制液量盎司", "美制液量盎司", "US fluid ounce"},
            {"0.0147867647813", "0", "汤匙", "湯匙", "Tablespoon"},
            {"0.00492892159375", "0", "茶匙", "茶匙", "Teaspoon"},
            {"28.316846592", "0", "立方英尺", "立方英尺", "Cubic foot"},
            {"0.016387064", "0", "立方英寸", "立方英吋", "Cubic inch"},
            {"0.000001", "0", "微升", "微升", "Microlitre"},
            {"1.1365225", "0", "英制夸脱", "英制夸脫", "Imperial quart"},
            {"0.56826125", "0", "英制品脱", "英制品脫", "Imperial pint"},
            {"158.987294928", "0", "石油桶", "石油桶", "Oil barrel"},

            {"35.23907016688", "0", "美制蒲式耳", "美制蒲式耳", "US bushel"},
            {"36.36872", "0", "英制蒲式耳", "英制蒲式耳", "Imperial bushel"},
    };

    private static final String[][] SPEED = {
            {"1", "0", "米每秒", "公尺每秒", "Metre per second"},
            {"0.277777777778", "0", "千米每小时", "公里每小時", "Kilometre per hour"},
            {"0.44704", "0", "英里每小时", "英里每小時", "Mile per hour"},
            {"0.514444444444", "0", "节", "節", "Knot"},
            {"0.3048", "0", "英尺每秒", "英尺每秒", "Foot per second"},
            {"340.3", "0", "马赫", "馬赫", "Mach"},
            {"16.6666666667", "0", "千米每分钟", "公里每分鐘", "Kilometre per minute"},
            {"26.8224", "0", "英里每分钟", "英里每分鐘", "Mile per minute"},
            {"1000", "0", "千米每秒", "公里每秒", "Kilometre per second"},
            {"0.01", "0", "厘米每秒", "公分每秒", "Centimetre per second"},
            {"0.00508", "0", "英尺每分钟", "英尺每分鐘", "Foot per minute"},
            {"1609.344", "0", "英里每秒", "英里每秒", "Mile per second"},

            {"299792458", "0", "光速", "光速", "Speed of light"},
    };

    private static final String[][] TEMP = {
            {"1", "273.15", "摄氏度", "攝氏度", "Celsius"},
            {"0.555555555556", "255.372222222", "华氏度", "華氏度", "Fahrenheit"},
            {"1", "0", "开尔文", "克耳文", "Kelvin"},
            {"0.555555555556", "0", "兰氏度", "蘭氏度", "Rankine"},
            {"1.25", "273.15", "列氏度", "列氏度", "Réaumur"},

    };

    private static final String[][] PRESS = {
            {"1", "0", "帕", "帕", "Pascal"},
            {"1000", "0", "千帕", "千帕", "Kilopascal"},
            {"1000000", "0", "兆帕", "兆帕", "Megapascal"},
            {"100000", "0", "巴", "巴", "Bar"},
            {"101325", "0", "标准大气压", "標準大氣壓", "Atmosphere"},
            {"133.322387415", "0", "毫米汞柱", "毫米汞柱", "Millimetre of mercury"},
            {"6894.757293168", "0", "磅每平方英寸", "磅每平方英吋", "Pound per square inch"},
            {"98066.5", "0", "公斤力每平方厘米", "公斤力每平方公分", "Kilogram-force per square centimetre"},
            {"100", "0", "百帕", "百帕", "Hectopascal"},
            {"133.322368421", "0", "托", "托", "Torr"},
            {"0.1", "0", "微巴", "微巴", "Microbar"},
            {"9.80665", "0", "毫米水柱", "毫米水柱", "Millimetre of water"},

    };

    private static final String[][] ENERGY = {
            {"1", "0", "焦耳", "焦耳", "Joule"},
            {"1000", "0", "千焦", "千焦", "Kilojoule"},
            {"4.184", "0", "卡", "卡", "Calorie"},
            {"4184", "0", "千卡", "千卡", "Kilocalorie"},
            {"3600", "0", "瓦时", "瓦時", "Watt hour"},
            {"3600000", "0", "千瓦时", "千瓦時", "Kilowatt hour"},
            {"1055.05585262", "0", "英热单位", "英熱單位", "British thermal unit"},
            {"1.602176634e-19", "0", "电子伏", "電子伏", "Electronvolt"},
            {"1.3558179483314", "0", "英尺磅", "英尺磅", "Foot-pound"},
            {"1000000", "0", "兆焦", "兆焦", "Megajoule"},
            {"0.0000001", "0", "尔格", "爾格", "Erg"},
            {"105505585.262", "0", "撒姆", "撒姆", "Therm"},
            {"4184000000", "0", "吨 TNT", "噸 TNT", "Ton of TNT"},
            {"1000", "0", "千瓦秒", "千瓦秒", "Kilowatt second"},

            {"2647795.5", "0", "马力时", "馬力時", "Horsepower hour"},
    };

    private static final String[][] POWER = {
            {"1", "0", "瓦", "瓦", "Watt"},
            {"1000", "0", "千瓦", "千瓦", "Kilowatt"},
            {"1000000", "0", "兆瓦", "兆瓦", "Megawatt"},
            {"745.6998715823", "0", "英制马力", "英制馬力", "Horsepower"},
            {"735.49875", "0", "公制马力", "公制馬力", "Metric horsepower"},
            {"0.29307107017", "0", "英热每小时", "英熱每小時", "BTU per hour"},
            {"4.184", "0", "卡每秒", "卡每秒", "Calorie per second"},
            {"0.001", "0", "毫瓦", "毫瓦", "Milliwatt"},
            {"1000000000", "0", "吉瓦", "吉瓦", "Gigawatt"},
            {"3516.8528420667", "0", "冷吨", "冷噸", "Refrigeration ton"},
            {"0.001163", "0", "卡每小时", "卡每小時", "Calorie per hour"},

    };

    private static final String[][] DATA = {
            {"1", "0", "字节", "位元組", "Byte"},
            {"0.125", "0", "比特", "位元", "Bit"},
            {"1024", "0", "千字节", "千位元組", "Kilobyte"},
            {"1048576", "0", "兆字节", "兆位元組", "Megabyte"},
            {"1073741824", "0", "吉字节", "吉位元組", "Gigabyte"},
            {"1099511627776", "0", "太字节", "太位元組", "Terabyte"},
            {"1125899906842624", "0", "拍字节", "拍位元組", "Petabyte"},
            {"1152921504606846976", "0", "艾字节", "艾位元組", "Exabyte"},
            {"125", "0", "千比特", "千位元", "Kilobit"},
            {"125000", "0", "兆比特", "兆位元", "Megabit"},
            {"125000000", "0", "吉比特", "吉位元", "Gigabit"},
            {"1000000000", "0", "千兆字节", "十億位元組", "Gigabyte (decimal)"},

    };

    private static final String[][] TIME = {
            {"1", "0", "秒", "秒", "Second"},
            {"0.001", "0", "毫秒", "毫秒", "Millisecond"},
            {"60", "0", "分钟", "分鐘", "Minute"},
            {"3600", "0", "小时", "小時", "Hour"},
            {"86400", "0", "天", "天", "Day"},
            {"604800", "0", "周", "週", "Week"},
            {"2592000", "0", "月（30 天）", "月（30 天）", "Month of 30 days"},
            {"31536000", "0", "年（365 天）", "年（365 天）", "Year of 365 days"},
            {"0.000001", "0", "微秒", "微秒", "Microsecond"},
            {"0.000000001", "0", "纳秒", "奈秒", "Nanosecond"},
            {"315576000", "0", "十年", "十年", "Decade"},
            {"3155760000", "0", "世纪", "世紀", "Century"},

    };

    private static final String[][] ANGLE = {
            {"1", "0", "度", "度", "Degree"},
            {"57.29577951308232", "0", "弧度", "弧度", "Radian"},
            {"0.9", "0", "百分度", "百分度", "Gradian"},
            {"360", "0", "圈", "圈", "Turn"},
            {"0.0166666666667", "0", "角分", "角分", "Arcminute"},
            {"0.000277777778", "0", "角秒", "角秒", "Arcsecond"},
            {"0.05625", "0", "密位", "密位", "Mil"},
            {"90", "0", "直角", "直角", "Right angle"},

    };

    private static final String[][] FORCE = {
            {"1", "0", "牛顿", "牛頓", "Newton"},
            {"1000", "0", "千牛", "千牛", "Kilonewton"},
            {"9.80665", "0", "公斤力", "公斤力", "Kilogram-force"},
            {"4.4482216152605", "0", "磅力", "磅力", "Pound-force"},
            {"0.00001", "0", "达因", "達因", "Dyne"},
            {"1000", "0", "斯坦", "斯坦", "Sthène"},
            {"0.27801385095378", "0", "盎司力", "盎司力", "Ounce-force"},
            {"4448.2216152605", "0", "千磅力", "千磅力", "Kip"},

    };

    private static final String[][] FREQ = {
            {"1", "0", "赫兹", "赫茲", "Hertz"},
            {"1000", "0", "千赫", "千赫", "Kilohertz"},
            {"1000000", "0", "兆赫", "兆赫", "Megahertz"},
            {"1000000000", "0", "吉赫", "吉赫", "Gigahertz"},
            {"0.0166666666667", "0", "转每分", "轉每分", "Revolution per minute"},

    };

    private static final String[][] ILLUM = {
            {"1", "0", "勒克斯", "勒克斯", "Lux"},
            {"10.7639104167", "0", "英尺烛光", "英尺燭光", "Foot-candle"},
            {"10000", "0", "辐透", "輻透", "Phot"},
            {"1000", "0", "千勒克斯", "千勒克斯", "Kilolux"},
            {"0.001", "0", "诺克斯", "諾克斯", "Nox"},

    };

    private static final String[][] RAD = {
            {"1", "0", "戈瑞", "戈瑞", "Gray"},
            {"0.01", "0", "拉德", "拉德", "Rad"},
            {"0.001", "0", "毫戈瑞", "毫戈瑞", "Milligray"},
            {"0.000001", "0", "微戈瑞", "微戈瑞", "Microgray"},
            {"1", "0", "希沃特", "希沃特", "Sievert"},

    };

    private static final String[][] TORQUE = {
            {"1", "0", "牛顿米", "牛頓米", "Newton metre"},
            {"9.80665", "0", "公斤力米", "公斤力米", "Kilogram-force metre"},
            {"1.3558179483", "0", "磅力英尺", "磅力英尺", "Pound-force foot"},
            {"0.00001", "0", "达因厘米", "達因公分", "Dyne centimetre"},
            {"0.0070615518", "0", "盎司力英寸", "盎司力英吋", "Ounce-force inch"},

    };

    private static final String[][] DENSITY = {
            {"1", "0", "千克每立方米", "公斤每立方公尺", "Kilogram per cubic metre"},
            {"1000", "0", "克每立方厘米", "公克每立方公分", "Gram per cubic centimetre"},
            {"16.01846337396", "0", "磅每立方英尺", "磅每立方英尺", "Pound per cubic foot"},
            {"1", "0", "克每升", "公克每公升", "Gram per litre"},
            {"99.77637266", "0", "磅每加仑", "磅每加侖", "Pound per gallon"},

    };

    private static final String[][] VISC = {
            {"1", "0", "毫帕秒", "毫帕秒", "Millipascal second"},
            {"1000", "0", "帕秒", "帕秒", "Pascal second"},
            {"100", "0", "泊", "泊", "Poise"},
            {"1", "0", "厘泊", "厘泊", "Centipoise"},

    };

    private static final String[][] FLOW = {
            {"1", "0", "升每分钟", "公升每分鐘", "Litre per minute"},
            {"16.6666666667", "0", "立方米每小时", "立方公尺每小時", "Cubic metre per hour"},
            {"3.785411784", "0", "美制加仑每分钟", "美制加侖每分鐘", "US gallon per minute"},
            {"28.316846592", "0", "立方英尺每分钟", "立方英尺每分鐘", "Cubic foot per minute"},
            {"0.06", "0", "毫升每秒", "毫升每秒", "Millilitre per second"},

    };

    private static final String[][] COOK = {
            {"1000", "0", "千克", "公斤", "Kilogram"},
            {"1", "0", "克", "公克", "Gram"},
            {"120", "0", "杯面粉（约）", "杯麵粉（約）", "Cup of flour"},
            {"200", "0", "杯白糖（约）", "杯白糖（約）", "Cup of sugar"},
            {"15", "0", "汤匙（约）", "湯匙（約）", "Tablespoon"},
            {"5", "0", "茶匙（约）", "茶匙（約）", "Teaspoon"},
            {"28.349523125", "0", "盎司（约）", "盎司（約）", "Ounce"},
            {"453.59237", "0", "磅（约）", "磅（約）", "Pound"},
            {"1", "0", "毫升水", "毫升水", "Millilitre of water"},
            {"240", "0", "杯水", "杯水", "Cup of water"},

    };


    private static final String[][] RATE = {
            {"1", "0", "比特每秒", "位元每秒", "Bit per second"},
            {"1000", "0", "千比特每秒", "千位元每秒", "Kilobit per second"},
            {"1000000", "0", "兆比特每秒", "兆位元每秒", "Megabit per second"},
            {"1000000000", "0", "吉比特每秒", "吉位元每秒", "Gigabit per second"},
            {"8", "0", "字节每秒", "位元組每秒", "Byte per second"},
            {"8000", "0", "千字节每秒", "千位元組每秒", "Kilobyte per second"},
            {"8000000", "0", "兆字节每秒", "兆位元組每秒", "Megabyte per second"},
            {"8000000000", "0", "吉字节每秒", "吉位元組每秒", "Gigabyte per second"},
    };

    private static final String[][] FUEL = {
            {"1", "0", "千米每升", "公里每公升", "Kilometre per litre"},
            {"0.4251437075", "0", "英里每美制加仑", "英里每美制加侖", "Mile per US gallon"},
            {"0.3540061899", "0", "英里每英制加仑", "英里每英制加侖", "Mile per Imperial gallon"},
            {"1.609344", "0", "英里每升", "英里每公升", "Mile per litre"},
            {"0.2641720524", "0", "千米每美制加仑", "公里每美制加侖", "Kilometre per US gallon"},
    };

    private static final String[][] VOLT = {
            {"1", "0", "伏", "伏", "Volt"},
            {"0.001", "0", "毫伏", "毫伏", "Millivolt"},
            {"1000", "0", "千伏", "千伏", "Kilovolt"},
            {"1000000", "0", "兆伏", "兆伏", "Megavolt"},
    };

    private static final String[][] AMP = {
            {"1", "0", "安", "安", "Ampere"},
            {"0.001", "0", "毫安", "毫安", "Milliampere"},
            {"0.000001", "0", "微安", "微安", "Microampere"},
            {"1000", "0", "千安", "千安", "Kiloampere"},
    };

    private static final String[][] OHM = {
            {"1", "0", "欧姆", "歐姆", "Ohm"},
            {"0.001", "0", "毫欧", "毫歐", "Milliohm"},
            {"1000", "0", "千欧", "千歐", "Kilohm"},
            {"1000000", "0", "兆欧", "兆歐", "Megohm"},
    };

    private static final String[][] CAP = {
            {"1", "0", "法", "法拉", "Farad"},
            {"0.001", "0", "毫法", "毫法拉", "Millifarad"},
            {"0.000001", "0", "微法", "微法拉", "Microfarad"},
            {"0.000000001", "0", "纳法", "奈法拉", "Nanofarad"},
            {"0.000000000001", "0", "皮法", "皮法拉", "Picofarad"},
    };

    private static final String[][] IND = {
            {"1", "0", "亨", "亨利", "Henry"},
            {"0.001", "0", "毫亨", "毫亨利", "Millihenry"},
            {"0.000001", "0", "微亨", "微亨利", "Microhenry"},
            {"0.000000001", "0", "纳亨", "奈亨利", "Nanohenry"},
    };

    private static final String[][] CHARGE = {
            {"1", "0", "库仑", "庫侖", "Coulomb"},
            {"3.6", "0", "毫安时", "毫安時", "Milliampere hour"},
            {"3600", "0", "安时", "安時", "Ampere hour"},
            {"0.0036", "0", "微安时", "微安時", "Microampere hour"},
    };

    private static final String[][] LUM = {
            {"1", "0", "坎德拉每平方米", "坎德拉每平方公尺", "Candela per square metre"},
            {"1", "0", "尼特", "尼特", "Nit"},
            {"3.4262591", "0", "英尺朗伯", "英尺朗伯", "Foot-lambert"},
    };

    private static final String[][] AVEL = {
            {"1", "0", "弧度每秒", "弧度每秒", "Radian per second"},
            {"0.10471975512", "0", "转每分", "轉每分", "Revolution per minute"},
            {"0.01745329252", "0", "度每秒", "度每秒", "Degree per second"},
            {"6.28318530718", "0", "圈每秒", "圈每秒", "Turn per second"},
    };

    private static final String[][] THERM = {
            {"1", "0", "瓦每米开尔文", "瓦每公尺克耳文", "Watt per metre kelvin"},
            {"0.01", "0", "瓦每厘米摄氏度", "瓦每公分攝氏度", "Watt per centimetre Celsius"},
            {"1.7307346664", "0", "英热每小时英尺华氏度", "英熱每小時英尺華氏度", "BTU per hour foot Fahrenheit"},
    };

    static void addAll() {
        qty("len", "长度", "長度", "Length", LEN);
        qty("mass", "质量", "質量", "Mass", MASS);
        qty("area", "面积", "面積", "Area", AREA);
        qty("vol", "容积", "容積", "Volume", VOL);
        qty("speed", "速度", "速度", "Speed", SPEED);
        qty("temp", "温度", "溫度", "Temperature", TEMP);
        qty("press", "压力", "壓力", "Pressure", PRESS);
        qty("energy", "能量", "能量", "Energy", ENERGY);
        qty("power", "功率", "功率", "Power", POWER);
        qty("data", "数据量", "資料量", "Data size", DATA);
        qty("time", "时长", "時長", "Duration", TIME);
        qty("angle", "角度", "角度", "Angle", ANGLE);
        qty("force", "力", "力", "Force", FORCE);
        qty("freq", "频率", "頻率", "Frequency", FREQ);
        qty("illum", "照度", "照度", "Illuminance", ILLUM);
        qty("rad", "辐射剂量", "輻射劑量", "Radiation dose", RAD);
        qty("torque", "扭矩", "扭矩", "Torque", TORQUE);
        qty("density", "密度", "密度", "Density", DENSITY);
        qty("visc", "黏度", "黏度", "Viscosity", VISC);
        qty("flow", "流量", "流量", "Flow rate", FLOW);
        qty("cook", "厨房称量", "廚房稱量", "Cooking weight", COOK);
        qty("rate", "数据速率", "資料速率", "Data rate", RATE);
        qty("fuel", "油耗", "油耗", "Fuel economy", FUEL);
        qty("volt", "电压", "電壓", "Voltage", VOLT);
        qty("amp", "电流", "電流", "Current", AMP);
        qty("ohm", "电阻", "電阻", "Resistance", OHM);
        qty("cap", "电容", "電容", "Capacitance", CAP);
        qty("ind", "电感", "電感", "Inductance", IND);
        qty("charge", "电荷量", "電荷量", "Charge", CHARGE);
        qty("lum", "亮度", "亮度", "Luminance", LUM);
        qty("avel", "角速度", "角速度", "Angular velocity", AVEL);
        qty("therm", "导热率", "導熱率", "Thermal conductivity", THERM);
    }

    private static void qty(String key, String zh, String tw, String en, final String[][] units) {
        for (int i = 0; i < units.length; i++) {
            for (int j = 0; j < units.length; j++) {
                if (i == j) continue;
                final String[] a = units[i];
                final String[] b = units[j];
                final double fa = Double.parseDouble(a[0]), oa = Double.parseDouble(a[1]);
                final double fb = Double.parseDouble(b[0]), ob = Double.parseDouble(b[1]);
                final String src = a[2] + " → " + b[2];
                Tool tool = new Tool("u." + key + "." + i + "_" + j, "u." + key,
                        src, a[3] + " → " + b[3], a[4] + " to " + b[4],
                        "把" + zh + "的" + a[2] + "换算成" + b[2] + "，输入一个数值即可。",
                        "把" + tw + "的" + a[3] + "換算成" + b[3] + "，輸入一個數值即可。",
                        "Convert " + en.toLowerCase(Locale.US) + " from " + a[4] + " to " + b[4] + ".",
                        new Tool.In[]{Gen.num()},
                        (c, in) -> {
                            double v = Gen.n(in, 0);
                            double out = (v * fa + oa - ob) / fb;
                            return Gen.f(v, 6) + " " + L.t(c, a[2], a[3], a[4]) + " = "
                                    + Gen.f(out, 6) + " " + L.t(c, b[2], b[3], b[4]);
                        }, false);
                Tools.add(tool);
            }
        }
    }
}
