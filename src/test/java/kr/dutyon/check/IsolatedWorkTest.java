package kr.dutyon.check;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import static org.junit.jupiter.api.Assertions.*;

class IsolatedWorkTest {
    static Stream<Arguments> cases() throws Exception {
        return Files.readAllLines(Path.of("examples/check-cases.tsv")).stream().skip(1)
            .map(line -> Arguments.of((Object[])line.split("\t")));
    }
    String format(List<LocalDate> dates) {
        return dates.isEmpty() ? "-" : dates.stream().map(Object::toString).collect(Collectors.joining(","));
    }
    @ParameterizedTest(name="{0}")
    @MethodSource("cases")
    void run(String id,String start,String month,String tokens,String confirmed,String unknown) {
        var result=IsolatedWork.detect(LocalDate.parse(start),YearMonth.parse(month),List.of(tokens.split(" ")));
        assertEquals(confirmed,format(result.confirmed()));
        assertEquals(unknown,format(result.unknown()));
    }
    @Test void invalidCode(){
        assertThrows(IllegalArgumentException.class,()->IsolatedWork.detect(LocalDate.now(),YearMonth.now(),List.of("X")));
    }
}
