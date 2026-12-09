package org.muslimtechnician.muajjin;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.text.DateFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public final class NativePresentation {
    private static final String[] KEYS={"fajr","sunrise","dhuhr","asr","maghrib","isha","current","next","now","in","at","iqama","startsIn","am","pm","remainingHours","remainingMinutes","recovery"};
    private static final String[] ENGLISH={"Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha","Current Salat","Next Salat","Now","in","at","Iqama","Starts in","AM","PM","{{hours}}h {{minutes}}m","{{minutes}}m","Open Muajjin to restore prayer settings"};
    public static final class IqamaConfig {
        public static final int MODE_OFF = 0;
        public static final int MODE_GAP = 1;
        public static final int MODE_FIXED = 2;
        static final String[] PRAYER_KEYS = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
        public final boolean skipFridayDhuhr;
        private final int[] modes;
        private final int[] gapMinutes;
        private final int[] fixedHours;
        private final int[] fixedMinutes;

        public IqamaConfig(boolean skipFridayDhuhr, int[] modes, int[] gapMinutes, int[] fixedHours, int[] fixedMinutes) {
            this.skipFridayDhuhr = skipFridayDhuhr;
            this.modes = modes.clone();
            this.gapMinutes = gapMinutes.clone();
            this.fixedHours = fixedHours.clone();
            this.fixedMinutes = fixedMinutes.clone();
        }

        public static IqamaConfig gaps(boolean skipFridayDhuhr, int fajr, int dhuhr, int asr, int maghrib, int isha) {
            int[] values = {fajr, dhuhr, asr, maghrib, isha};
            int[] modes = new int[5];
            int[] gaps = new int[5];
            for (int i = 0; i < 5; i++) {
                if (values[i] >= 1 && values[i] <= 90) {
                    modes[i] = MODE_GAP;
                    gaps[i] = values[i];
                }
            }
            return new IqamaConfig(skipFridayDhuhr, modes, gaps, new int[5], new int[5]);
        }

        public boolean hasAnyRule() {
            for (int mode : modes) if (mode != MODE_OFF) return true;
            return false;
        }

        public long resolve(int prayerIndex, long startMs, long boundaryMs, TimeZone zone) {
            if (prayerIndex < 0 || prayerIndex >= 5 || startMs <= 0L || boundaryMs <= startMs) return 0L;
            int mode = modes[prayerIndex];
            if (mode == MODE_OFF) return 0L;
            if (skipFridayDhuhr && prayerIndex == 1) {
                Calendar startCal = Calendar.getInstance(zone);
                startCal.setTimeInMillis(startMs);
                if (startCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) return 0L;
            }
            long result = 0L;
            if (mode == MODE_GAP) {
                int mins = gapMinutes[prayerIndex];
                if (mins < 1 || mins > 90) return 0L;
                result = startMs + mins * 60_000L;
            } else if (mode == MODE_FIXED) {
                Calendar startCal = Calendar.getInstance(zone);
                startCal.setTimeInMillis(startMs);
                Calendar boundCal = Calendar.getInstance(zone);
                boundCal.setTimeInMillis(boundaryMs);
                Calendar targetCal = (Calendar) startCal.clone();
                targetCal.set(Calendar.HOUR_OF_DAY, fixedHours[prayerIndex]);
                targetCal.set(Calendar.MINUTE, fixedMinutes[prayerIndex]);
                targetCal.set(Calendar.SECOND, 0);
                targetCal.set(Calendar.MILLISECOND, 0);
                boolean crossesMidnight = prayerIndex == 4
                        || boundCal.get(Calendar.YEAR) != startCal.get(Calendar.YEAR)
                        || boundCal.get(Calendar.DAY_OF_YEAR) != startCal.get(Calendar.DAY_OF_YEAR);
                if (crossesMidnight && targetCal.getTimeInMillis() < startMs) {
                    targetCal.add(Calendar.DATE, 1);
                }
                result = targetCal.getTimeInMillis();
            }
            return (result > startMs && result < boundaryMs) ? result : 0L;
        }

        static IqamaConfig parse(Object raw) {
            if (!(raw instanceof JSONObject)) return null;
            JSONObject obj = (JSONObject) raw;
            boolean skipFriday = !Boolean.FALSE.equals(obj.opt("skipFridayDhuhr"));
            JSONObject rulesObj = obj.optJSONObject("rules");
            if (rulesObj == null) return null;
            int[] modes = new int[5];
            int[] gaps = new int[5];
            int[] hours = new int[5];
            int[] mins = new int[5];
            boolean any = false;
            for (int i = 0; i < 5; i++) {
                JSONObject rule = rulesObj.optJSONObject(PRAYER_KEYS[i]);
                if (rule == null) continue;
                Object modeObj = rule.opt("mode");
                if ("gap".equals(modeObj)) {
                    Object mObj = rule.opt("minutes");
                    if (mObj instanceof Number) {
                        double d = ((Number) mObj).doubleValue();
                        if (Double.isFinite(d) && d == Math.rint(d) && d >= 1 && d <= 90) {
                            modes[i] = MODE_GAP;
                            gaps[i] = (int) d;
                            any = true;
                        }
                    }
                } else if ("fixed".equals(modeObj)) {
                    Object cObj = rule.opt("clock");
                    if (cObj instanceof String) {
                        String clock = (String) cObj;
                        if (clock.matches("([01]\\d|2[0-3]):[0-5]\\d")) {
                            modes[i] = MODE_FIXED;
                            hours[i] = Integer.parseInt(clock.substring(0, 2));
                            mins[i] = Integer.parseInt(clock.substring(3, 5));
                            any = true;
                        }
                    }
                }
            }
            return any ? new IqamaConfig(skipFriday, modes, gaps, hours, mins) : null;
        }

        JSONObject json() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("skipFridayDhuhr", skipFridayDhuhr);
            JSONObject rulesObj = new JSONObject();
            for (int i = 0; i < 5; i++) {
                JSONObject rule = new JSONObject();
                if (modes[i] == MODE_GAP) {
                    rule.put("mode", "gap");
                    rule.put("minutes", gapMinutes[i]);
                } else if (modes[i] == MODE_FIXED) {
                    rule.put("mode", "fixed");
                    rule.put("clock", String.format(Locale.US, "%02d:%02d", fixedHours[i], fixedMinutes[i]));
                } else {
                    rule.put("mode", "off");
                }
                rulesObj.put(PRAYER_KEYS[i], rule);
            }
            obj.put("rules", rulesObj);
            return obj;
        }
    }
    public final String language,direction,timeFormat,locationName,theme;
    public final long hijriAdjustment;
    public final boolean hijriDateChangeAtMaghrib;
    /** Widget-only two-state type scale; Normal (false) preserves existing sizes. */
    public final boolean widgetLargeText;
    public final IqamaConfig iqama;
    private final Map<String,String> labels;
    private final String[] months;
    private NativePresentation(String language,String direction,String timeFormat,String location,long adjustment,boolean rollover,boolean widgetLargeText,String theme,IqamaConfig iqama,Map<String,String> labels,String[] months) {
        this.language=language;this.direction=direction;this.timeFormat=timeFormat;this.locationName=location;
        this.hijriAdjustment=adjustment;this.hijriDateChangeAtMaghrib=rollover;this.widgetLargeText=widgetLargeText;this.theme=theme;
        this.iqama=iqama;
        this.labels=Collections.unmodifiableMap(new LinkedHashMap<>(labels));this.months=months.clone();
    }
    public static NativePresentation defaults(String location) {
        Map<String,String> labels=new LinkedHashMap<>();for(int i=0;i<KEYS.length;i++) labels.put(KEYS[i],ENGLISH[i]);
        return new NativePresentation("en","ltr","system",location,0,true,false,"system",null,labels,new String[]{"Muharram","Safar","Rabi al-Awwal","Rabi al-Thani","Jumada al-Awwal","Jumada al-Thani","Rajab","Sha'ban","Ramadan","Shawwal","Dhu al-Qi'dah","Dhu al-Hijjah"});
    }
    public static NativePresentation parse(JSONObject json) throws JSONException {
        if(NativeScheduleStore.integer(json,"schema")!=2) throw new IllegalArgumentException("Unsupported presentation schema");
        String language=text(json,"language",64),direction=text(json,"direction",3),format=text(json,"timeFormat",6);
        if(!direction.equals("ltr")&&!direction.equals("rtl")) throw new IllegalArgumentException("Invalid presentation direction");
        if(!format.equals("system")&&!format.equals("12h")&&!format.equals("24h")) throw new IllegalArgumentException("Invalid time format");
        String location=text(json,"locationName",256,true);
        Object rawAdjustment=json.get("hijriAdjustment");
        if(!(rawAdjustment instanceof Number)) throw new IllegalArgumentException("Hijri adjustment must be numeric");
        double numericAdjustment=((Number)rawAdjustment).doubleValue();
        if(!Double.isFinite(numericAdjustment)||numericAdjustment!=Math.rint(numericAdjustment)||Math.abs(numericAdjustment)>9007199254740991d)
            throw new IllegalArgumentException("Hijri adjustment must be an exact JavaScript integer");
        long adjustment=((Number)rawAdjustment).longValue();
        Object rollover=json.get("hijriDateChangeAtMaghrib");if(!(rollover instanceof Boolean)) throw new IllegalArgumentException("Hijri rollover must be boolean");
        JSONObject incoming=json.getJSONObject("labels");Map<String,String> labels=new LinkedHashMap<>();
        for(int i=0;i<KEYS.length;i++) {
            String key=KEYS[i];
            if("iqama".equals(key)&&!incoming.has(key)) labels.put(key,"rtl".equals(direction)?"إقامة":language.startsWith("bn")?"ইকামত":"Iqama");
            else labels.put(key,text(incoming,key,8192));
        }
        if(!labels.get("remainingHours").contains("{{hours}}")||!labels.get("remainingHours").contains("{{minutes}}")||!labels.get("remainingMinutes").contains("{{minutes}}"))
            throw new IllegalArgumentException("Missing remaining-time placeholders");
        JSONArray array=json.getJSONArray("months");if(array.length()!=12) throw new IllegalArgumentException("Exactly 12 Hijri months required");
        String[] months=new String[12];for(int i=0;i<12;i++) {Object value=array.get(i);if(!(value instanceof String)||((String)value).trim().isEmpty()||((String)value).length()>8192) throw new IllegalArgumentException("Invalid Hijri month");months[i]=(String)value;}
        // Field-local recovery: an older or malformed value resets only this
        // preference instead of discarding the surrounding presentation.
        boolean widgetLargeText=Boolean.TRUE.equals(json.opt("widgetLargeText"));
        Object rawTheme=json.opt("theme");
        String theme="light".equals(rawTheme)?"light":"dark".equals(rawTheme)?"dark":"system";
        IqamaConfig iqama=IqamaConfig.parse(json.opt("iqama"));
        return new NativePresentation(language,direction,format,location,adjustment,(Boolean)rollover,widgetLargeText,theme,iqama,labels,months);
    }
    static String text(JSONObject json,String key,int max) throws JSONException {return text(json,key,max,false);}
    static String text(JSONObject json,String key,int max,boolean empty) throws JSONException {
        Object value=json.get(key);if(!(value instanceof String)||(!empty&&((String)value).trim().isEmpty())||((String)value).length()>max)
            throw new IllegalArgumentException("Invalid text: "+key);return (String)value;
    }
    public String label(String key) {String label=labels.get(key);return label==null?"":label;}
    public Locale locale() {Locale result=Locale.forLanguageTag(language.replace('_','-'));return result.getLanguage().isEmpty()?Locale.getDefault():result;}
    public SimpleDateFormat clockFormatter(Context context) {
        return clockFormatter(context,locale());
    }
    public SimpleDateFormat clockFormatter(Context context,Locale numericLocale) {
        boolean is24=timeFormat.equals("24h")||(timeFormat.equals("system")&&android.text.format.DateFormat.is24HourFormat(context));
        SimpleDateFormat formatter=new SimpleDateFormat(is24?"HH:mm":"h:mm a",numericLocale);
        NumberFormat numbers=NumberFormat.getIntegerInstance(numericLocale);numbers.setGroupingUsed(false);formatter.setNumberFormat(numbers);
        DateFormatSymbols symbols=formatter.getDateFormatSymbols();symbols.setAmPmStrings(new String[]{label("am"),label("pm")});formatter.setDateFormatSymbols(symbols);
        return formatter;
    }
    public String clock(SimpleDateFormat formatter,long epoch) {
        return epoch<=0 ? "--:--" : formatter.format(new Date(epoch));
    }
    public String remaining(long minutes) {
        NumberFormat f=NumberFormat.getIntegerInstance(locale());f.setGroupingUsed(false);
        return (minutes>60?label("remainingHours"):label("remainingMinutes")).replace("{{hours}}",f.format(minutes/60)).replace("{{minutes}}",f.format(minutes>60?minutes%60:minutes));
    }
    public String hijri(int[] date,Locale numericLocale) {NumberFormat f=NumberFormat.getIntegerInstance(numericLocale);f.setGroupingUsed(false);return f.format(date[0])+" "+months[date[1]-1]+" "+f.format(date[2]);}
    public JSONObject json() throws JSONException {
        JSONObject json=new JSONObject();json.put("schema",2);json.put("language",language);json.put("direction",direction);json.put("timeFormat",timeFormat);json.put("locationName",locationName);
        json.put("hijriAdjustment",hijriAdjustment);json.put("hijriDateChangeAtMaghrib",hijriDateChangeAtMaghrib);
        json.put("widgetLargeText",widgetLargeText);
        json.put("theme",theme);
        if(iqama!=null&&iqama.hasAnyRule()) json.put("iqama",iqama.json());
        json.put("labels",new JSONObject(labels));json.put("months",new JSONArray(months));return json;
    }
}
