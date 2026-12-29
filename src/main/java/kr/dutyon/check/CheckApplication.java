package kr.dutyon.check;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.*;
import java.io.*;
import java.time.*;
import java.util.*;
import java.net.*;
import java.net.http.*;
import java.net.http.HttpRequest;
import com.fasterxml.jackson.databind.*;

@SpringBootApplication
@RestController
@RequestMapping("/api")
public class CheckApplication {
    public static void main(String[] args){SpringApplication.run(CheckApplication.class,args);}
    private final Votes votes;
    private final ObjectMapper json;
    CheckApplication(Votes votes,ObjectMapper json){this.votes=votes;this.json=json;}

    @GetMapping("/template")
    ResponseEntity<byte[]> template(@RequestParam(defaultValue="2027-01") String month,
                                    @RequestParam(defaultValue="false") boolean demo)throws IOException{
        var ym=demo?YearMonth.of(2027,1):YearMonth.parse(month);
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=dutyon-"+ym+".xlsx")
            .contentType(MediaType.APPLICATION_OCTET_STREAM).body(Roster.template(ym,demo));
    }
    @GetMapping("/demo")
    Audit.Result demo()throws IOException{
        return new Audit(Roster.parse(new ByteArrayInputStream(Roster.template(YearMonth.of(2027,1),true)))).run();
    }
    @PostMapping("/audit")
    Audit.Result audit(@RequestParam("file") MultipartFile file){
        try(var in=file.getInputStream()){return new Audit(Roster.parse(in)).run();}
        catch(IllegalArgumentException e){throw e;}
        catch(Exception ex){throw new IllegalArgumentException("양식에 맞는 xlsx 파일과 ISO 날짜를 확인하세요.");}
    }
    @ExceptionHandler({IllegalArgumentException.class,java.time.format.DateTimeParseException.class})
    ResponseEntity<?> invalid(Exception ex){return ResponseEntity.badRequest().body(Map.of("error",Objects.toString(ex.getMessage(),"입력을 확인하세요.")));}

    record Pair(String a,String b){}
    @GetMapping("/pair")
    Pair pair(){
        String a=pattern(),b;
        do{b=pattern();}while(a.equals(b));
        return new Pair(a,b);
    }
    String pattern(){
        var parts=new ArrayList<>(List.of("DD","EE","DE","OO","OO","D","E","O","O"));
        Collections.shuffle(parts);
        return String.join("",parts);
    }
    static boolean valid(String s){return s!=null&&s.matches("[DEO]{14}");}
    record Answer(String participant,String a,String b,String choice,String reason,boolean consent){}
    @PostMapping(value="/vote",consumes=MediaType.APPLICATION_JSON_VALUE)
    void vote(@RequestBody Answer v){
        Roster.require(v.consent()&&v.participant()!=null&&v.participant().matches("[0-9a-f-]{36}")&&valid(v.a())&&valid(v.b())&&
            !v.a().equals(v.b())&&List.of("A","B","TIE").contains(v.choice())&&List.of("rest","changes","weekend","other").contains(v.reason()),"동의와 선택 항목을 확인하세요.");
        var row=new Vote();
        row.participant=v.participant();row.leftSeq=v.a();row.rightSeq=v.b();row.preference=v.choice();row.reason=v.reason();
        votes.save(row);
    }
    @GetMapping(value="/votes",produces="text/csv")
    ResponseEntity<String> export(){
        var buf=new StringBuilder("participant,a,b,choice,reason\n");
        for(Vote v:votes.findAll())buf.append(String.join(",",v.participant,v.leftSeq,v.rightSeq,v.preference,v.reason)).append("\n");
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=votes.csv").body(buf.toString());
    }
    @PostMapping("/compare")
    JsonNode compare(@RequestBody Pair p)throws Exception{
        Roster.require(valid(p.a())&&valid(p.b()),"가상 근무 조합을 확인하세요.");
        var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:8322/compare")).timeout(Duration.ofSeconds(3))
            .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(p))).build();
        try(var client=HttpClient.newHttpClient()){
            var response=client.send(req,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()==200)return json.readTree(response.body());
        }catch(IOException ignored){}
        return json.createObjectNode().put("offline",true);
    }
}
@Entity
class Vote {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    String participant,leftSeq,rightSeq,preference,reason;
}
interface Votes extends JpaRepository<Vote,Long>{}

