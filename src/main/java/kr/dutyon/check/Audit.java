package kr.dutyon.check;

import java.time.*;
import java.util.*;
import static kr.dutyon.check.IsolatedWork.*;
import static kr.dutyon.check.Roster.*;

class Audit {
    record Finding(String type,String id,String date,String rule,String detail){}
    record Summary(String id,String role,int years,List<String> shifts,Map<String,Integer> counts,int balance,int weekends){}
    record Coverage(String date,String shift,int assigned,int effective,int required,List<String> missing){}
    record Result(String month,List<Summary> staff,List<Coverage> coverage,List<Finding> findings){}
    static final Map<String,Integer> START=Map.of("D",390,"E",840,"N",1290,"M",480,"S",480,"C",540);
    static final Map<String,Integer> END=Map.of("D",900,"E",1320,"N",1860,"M",1020,"S",1020,"C",960);
    final Roster r;
    final List<Finding> findings=new ArrayList<>();
    final List<Coverage> coverage=new ArrayList<>();
    final List<Summary> summaries=new ArrayList<>();
    final int len;
    Audit(Roster r){this.r=r;len=r.days().size();}
    Result run(){
        for(Staff s:r.staff())person(s);
        for(int i=0;i<len;i++)day(i);
        return new Result(r.month().toString(),summaries,coverage,findings);
    }
    void flag(String type,String id,int i,String rule,String detail){
        findings.add(new Finding(type,id,i<0?"월간":r.days().get(i).date().toString(),rule,detail));
    }
    void error(Staff s,int i,String rule,String detail){flag("위반",s.id(),i,rule,detail);}
    void person(Staff s){
        var current=s.shifts().subList(PRE,PRE+len);
        var counts=new TreeMap<String,Integer>();
        for(String c:current)counts.merge(c,1,Integer::sum);
        int n=counts.getOrDefault("N",0), al=counts.getOrDefault("AL",0);
        int off=al+counts.getOrDefault("O",0);
        boolean complete=!current.contains("?");
        int weekends=0;
        if(!complete)flag("미확인",s.id(),-1,"미입력","당월 빈칸이 있어 월 합계를 확정할 수 없습니다.");
        if(s.shifts().subList(PRE-6,PRE).contains("?"))
            flag("미확인",s.id(),0,"전월 기록","직전 6일의 기록을 확인하세요.");
        int target=1+s.extra();
        if(complete&&al!=target)error(s,-1,"연차","사용 "+al+"일 / 지정 "+target+"일");
        if(s.keep()){
            if(complete&&n+al!=15)error(s,-1,"야간전담","N + AL은 15회여야 합니다.");
        }else if(!s.fixed()){
            if(n>6)error(s,-1,"월 나이트","N "+n+"회 / 상한 6회");
            long goal=r.days().stream().filter(Day::off).count()+target;
            if(complete&&off!=goal)error(s,-1,"휴무 수","O + AL "+off+"일 / 필요 "+goal+"일");
        }
        var iso=detect(r.month().atDay(1).minusDays(PRE),r.month(),s.shifts());
        for(var date:iso.confirmed())flag(iso.confirmed().size()>1?"위반":"검토",s.id(),date.getDayOfMonth()-1,"퐁당퐁당","휴무 사이 단독 근무 · 월 "+iso.confirmed().size()+"회");
        for(var date:iso.unknown())flag("미확인",s.id(),date.getDayOfMonth()-1,"퐁당퐁당","양옆 기록 부족");
        if(s.trainee()){
            var mentor=r.staff().stream().filter(x->x.id().equals(s.mentor())&&!x.junior()&&!x.skills().isEmpty()).findFirst();
            if(mentor.isEmpty())error(s,-1,"교육 담당","차지 가능한 프리셉터가 필요합니다.");
            else for(int i=0;i<len;i++){
                String a=s.at(i),b=mentor.get().at(i);
                if(!a.equals("?")&&!b.equals("?")&&!a.equals(b)&&!(rest(a)&&rest(b)))error(s,i,"동일 듀티","프리셉터 "+s.mentor()+"와 다릅니다.");
            }
        }
        for(int i=0;i<len;i++){
            Day d=r.days().get(i);String c=s.at(i),p=s.at(i-1);
            if(c.equals("?"))continue;
            if(work(c)&&d.date().getDayOfWeek().getValue()>5)weekends++;
            if(s.fixed()){
                String code=s.role().equals("관리")?"S":"C";
                if(d.off()?!rest(c):!(c.equals(code)||c.equals("AL")))error(s,i,"평일 고정","평일 "+code+" 또는 AL, 휴일은 휴무");
                continue;
            }
            if(c.equals("S")||c.equals("C")){
                if(!s.id().equals(d.sub(c))||s.keep()||s.trainee())error(s,i,"대체 지정","대체 근무자 지정 불일치");
            }else if(work(c)&&(!s.allow().contains(c)||(s.keep()&&!c.equals("N"))||(s.trainee()&&c.equals("N"))))
                error(s,i,"허용 근무",c+" 배정 불가");
            if(work(c)&&work(p)){
                int mins=1440+START.get(c)-END.get(p);
                if(mins<660)error(s,i,"휴식 11시간",p+" → "+c+" · "+mins+"분");
            }
            if(c.equals("D")&&rest(p)&&s.at(i-2).equals("N"))error(s,i,"N-O-D","야간 후 휴무 하루 뒤 데이");
            var seven=s.shifts().subList(PRE+i-6,PRE+i+1);
            if(seven.stream().filter(IsolatedWork::work).count()>5)error(s,i,"연속 7일","종료일 기준 휴무 2일 미만");
            if(seven.subList(1,7).stream().allMatch(IsolatedWork::work))error(s,i,"연속 근무","6일 이상 근무");
        }
        if(!s.fixed())nights(s);
        summaries.add(new Summary(s.id(),s.role(),s.years(),current,counts,12+s.years()-al,weekends));
    }
    void nights(Staff s){
        for(int i=-5;i<len;i++){
            if(!s.at(i).equals("N"))continue;
            int start=i;
            while(start>-PRE&&s.at(start-1).equals("N"))start--;
            int size=i-start+1;
            if(s.keep()&&size>3&&i>=0)error(s,i,"야간전담","최대 3연속 N");
            String next=s.at(i+1);
            if(next.equals("N"))continue;
            if(s.keep()&&size==1&&i>=0&&!next.equals("?")&&!s.at(start-1).equals("?"))error(s,i,"야간전담","단독 N");
            int need=s.keep()?2:size;
            if(i+need<0)continue;
            for(int j=1;j<=need;j++){
                int t=i+j;
                if(t>=len+POST||s.at(t).equals("?")){
                    flag("미확인",s.id(),Math.max(0,i),"야간 후 휴무","월 경계 기록을 보완하세요.");break;
                }
                if(!rest(s.at(t))){
                    if(t>=0)error(s,Math.min(t,len-1),"야간 후 휴무",size+"연속 N 뒤 "+need+"일 휴무 필요");
                    break;
                }
            }
        }
    }
    // Find distinct qualified people for each charge position by augmenting paths.
    boolean assign(String task,List<Staff> pool,Map<Staff,String> used,Set<Staff> seen){
        for(Staff s:pool)if(s.skills().contains(task)&&seen.add(s)){
            if(!used.containsKey(s)||assign(used.get(s),pool,used,seen)){
                used.put(s,task);return true;
            }
        }
        return false;
    }
    void day(int i){
        Day d=r.days().get(i);
        boolean gap=r.staff().stream().anyMatch(s->s.at(i).equals("?"));
        for(String code:List.of("S","C")){
            long assigned=r.staff().stream().filter(s->s.at(i).equals(code)).count();
            if(assigned!=(d.off()?0:1))flag(gap?"미확인":"위반",code,i,"고정 인력","배치 "+assigned+"명");
            if(!d.sub(code).isBlank()&&r.staff().stream().noneMatch(s->!s.fixed()&&s.id().equals(d.sub(code))&&s.at(i).equals(code)))
                flag("위반",code,i,"대체 지정","지정한 대체자와 근무 불일치");
        }
        for(int j=0;j<3;j++){
            String c="DEN".substring(j,j+1);
            int need=d.need()[j];
            var all=r.staff().stream().filter(s->s.at(i).equals(c)).toList();
            var team=all.stream().filter(s->!s.trainee()&&!s.fixed()).toList();
            var used=new HashMap<Staff,String>();var missing=new ArrayList<String>();
            List<String> roles=need>=4?List.of("A","B","C"):need>=2?List.of("A","BC"):need==1?List.of("A"):List.of();
            for(String task:roles)if(!assign(task,team,used,new HashSet<>()))missing.add(task);
            coverage.add(new Coverage(d.date().toString(),c,all.size(),team.size(),need,missing));
            String status=gap?"미확인":"위반";
            if(team.size()<need)flag(status,c,i,"필수 인원","유효 "+team.size()+"명 / 필요 "+need+"명");
            if(!missing.isEmpty())flag(status,c,i,"차지 자격","동시 배정 불가 · "+String.join(", ",missing));
            if(!all.isEmpty()&&team.stream().noneMatch(s->!s.junior()))flag(status,c,i,"신규 단독","독립 비신규 필요");
            if(all.stream().filter(Staff::junior).count()>(j==2?1:2))flag("위반",c,i,"신규 상한","신규 인원 초과");
        }
    }
}
