package kr.dutyon.check;

import java.time.*;
import java.util.*;

public record IsolatedWork(List<LocalDate> confirmed, List<LocalDate> unknown) {
    static boolean rest(String c) { return Set.of("O","AL").contains(c); }
    static boolean work(String c) { return !rest(c) && !c.equals("?"); }
    static IsolatedWork detect(LocalDate start, YearMonth month, List<String> shifts) {
        for (String c : shifts) {
            if (!Set.of("D","E","N","M","S","C","O","AL","?").contains(c))
                throw new IllegalArgumentException("미등록 근무 코드");
        }
        List<LocalDate> yes = new ArrayList<>(), maybe = new ArrayList<>();
        for(int i=1; i<shifts.size()-1; i++) {
            var day=start.plusDays(i);
            if (!YearMonth.from(day).equals(month) || !work(shifts.get(i))) continue;
            String a=shifts.get(i-1), b=shifts.get(i+1);
            if (rest(a) && rest(b)) yes.add(day);
            else if (!work(a) && !work(b)) maybe.add(day);
        }
        return new IsolatedWork(yes,maybe);
    }
}
