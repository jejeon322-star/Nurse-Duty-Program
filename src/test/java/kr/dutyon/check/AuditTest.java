package kr.dutyon.check;

import java.io.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class AuditTest {
    Roster r;
    @BeforeEach void setup() throws Exception {
        r=Roster.parse(new ByteArrayInputStream(Roster.template(YearMonth.of(2027,1),true)));
    }
    @Test void baseline(){
        var a=new Audit(r).run();
        assertEquals(23,a.staff().size());
        assertEquals(93,a.coverage().size());
        assertEquals(328,a.coverage().stream().mapToInt(Audit.Coverage::required).sum());
        assertTrue(a.findings().isEmpty(),a.findings().toString());
    }
    @Test void missing(){
        r.staff().get(5).shifts().set(9,"?");
        assertTrue(new Audit(r).run().findings().stream().anyMatch(f->f.type().equals("미확인")));
    }
    @Test void distinct(){
        var s=r.staff().get(4);
        var a=new Audit(r);
        var used=new HashMap<Roster.Staff,String>();
        assertTrue(a.assign("A",List.of(s),used,new HashSet<>()));
        assertFalse(a.assign("BC",List.of(s),used,new HashSet<>()));
    }
    @Test void shortRest(){
        var row=r.staff().get(8).shifts();
        row.set(10,"E");row.set(11,"M");
        assertTrue(new Audit(r).run().findings().stream().anyMatch(f->f.rule().equals("휴식 11시간")&&f.detail().contains("600")));
    }
}
