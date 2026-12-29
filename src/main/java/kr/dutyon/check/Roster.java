package kr.dutyon.check;

import java.io.*;
import java.time.*;
import java.util.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;

record Roster(YearMonth month,List<Staff> staff,List<Day> days) {
    static final int PRE=10, POST=5;
    static final String[] HEAD={"직원ID","유형","허용","차지자격","프리셉터","근속년","추가AL"};
    static final String[] PLAN={"날짜","공휴일","D","E","N","S대체","C대체"};
    static final Set<String> ROLES=Set.of("일반","관리","소독","야간전담","신규","교육생");
    record Staff(String id,String role,String allow,Set<String> skills,String mentor,int years,int extra,List<String> shifts) {
        String at(int i){return shifts.get(PRE+i);}
        boolean trainee(){return role.equals("교육생");}
        boolean fixed(){return role.equals("관리")||role.equals("소독");}
        boolean keep(){return role.equals("야간전담");}
        boolean junior(){return trainee()||role.equals("신규");}
    }
    record Day(LocalDate date, boolean holiday, int d,int e,int n,String manager,String sterile){
        boolean off(){return holiday||date.getDayOfWeek().getValue()>5;}
        int[] need(){return new int[]{d,e,n};}
        String sub(String code){return code.equals("S")?manager:sterile;}
    }
    static void require(boolean ok,String msg){if(!ok) throw new IllegalArgumentException(msg);}
    static String get(Row row,int i){
        require(row!=null,"비어 있는 행이 있습니다.");
        var cell=row.getCell(i);
        if(cell==null)return "";
        require(cell.getCellType()!=CellType.FORMULA,"수식을 값으로 변환하세요. "+cell.getAddress());
        return new DataFormatter(Locale.ROOT).formatCellValue(cell).trim();
    }
    static int num(Row row,int i){
        String n=get(row,i);
        require(n.matches("[0-9]{1,2}"),(row.getRowNum()+1)+"행 "+(i+1)+"열에 0~99 숫자가 필요합니다.");
        return Integer.parseInt(n);
    }
    static void header(Sheet s,String[] h){
        require(s!=null,"근무표와 인력 시트가 필요합니다.");
        for(int i=0;i<h.length;i++)require(h[i].equals(get(s.getRow(0),i)),s.getSheetName()+" 헤더 확인 · "+h[i]);
    }
    static Roster parse(InputStream in)throws IOException {
        try(var wb=new XSSFWorkbook(in)){
            var s=wb.getSheet("근무표");var p=wb.getSheet("인력");
            header(s,HEAD);header(p,PLAN);
            require(s.getLastRowNum()>0 && s.getLastRowNum()<=100,"직원은 1~100명까지 지원합니다.");
            var month=YearMonth.from(LocalDate.parse(get(p.getRow(1),0)));
            int len=month.lengthOfMonth();
            require(p.getLastRowNum()==len,"인력 시트에 해당 월 전체 날짜를 입력하세요.");
            var days=new ArrayList<Day>();
            for(int j=1;j<=len;j++){
                var r=p.getRow(j);
                require(month.atDay(j).toString().equals(get(r,0)),"인력 시트 날짜 순서 확인 · "+j+"일");
                int h=num(r,1);
                require(h<=1,"공휴일은 0 또는 1입니다.");
                days.add(new Day(month.atDay(j),h==1,num(r,2),num(r,3),num(r,4),get(r,5),get(r,6)));
            }
            int width=HEAD.length+PRE+len+POST;
            require(s.getRow(0).getLastCellNum()==width,"날짜 열 개수를 확인하세요.");
            for(int j=-PRE;j<len+POST;j++)
                require(month.atDay(1).plusDays(j).toString().equals(get(s.getRow(0),HEAD.length+PRE+j)),"근무표 날짜 오류 · "+month.atDay(1).plusDays(j));
            var staff=new ArrayList<Staff>();var ids=new HashSet<String>();
            for(int k=1;k<=s.getLastRowNum();k++){
                var r=s.getRow(k);String id=get(r,0),role=get(r,1),allowed=get(r,2);
                require(id.matches("[가-힣A-Za-z0-9_-]{1,20}")&&ids.add(id),"직원 ID 형식 또는 중복 확인 · "+(k+1)+"행");
                require(ROLES.contains(role)&&allowed.matches("[DENMSC]+"),id+" 유형·허용 코드 확인");
                var skills=new HashSet<>(List.of(get(r,3).split(",")));
                require(Set.of("A","B","C","BC","-").containsAll(skills),id+" 자격 코드 오류");
                skills.remove("-");
                var shifts=new ArrayList<String>();
                for(int j=HEAD.length;j<width;j++){
                    String c=get(r,j);
                    if(c.isEmpty())c="?";
                    require(Set.of("D","E","N","S","C","M","O","AL","?").contains(c),id+" 미등록 코드 · "+get(s.getRow(0),j));
                    shifts.add(c);
                }
                staff.add(new Staff(id,role,allowed,skills,get(r,4),num(r,5),num(r,6),shifts));
            }
            return new Roster(month,staff,days);
        }
    }
    static void write(Row row,int j,String val){row.createCell(j).setCellValue(val);}
    static byte[] template(YearMonth month,boolean demo)throws IOException{
        try(var wb=new XSSFWorkbook();var out=new ByteArrayOutputStream()){
            var s=wb.createSheet("근무표");var p=wb.createSheet("인력");
            var head=wb.createCellStyle();head.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            var font=wb.createFont();font.setBold(true);font.setColor(IndexedColors.WHITE.getIndex());head.setFont(font);
            for(var sheet:List.of(s,p)){
                sheet.createFreezePane(sheet==s?1:0,1);
                var r=sheet.createRow(0);String[] h=sheet==s?HEAD:PLAN;
                for(int j=0;j<h.length;j++)write(r,j,h[j]);
            }
            int len=month.lengthOfMonth();
            for(int j=-PRE;j<len+POST;j++)write(s.getRow(0),HEAD.length+PRE+j,month.atDay(1).plusDays(j).toString());
            for(int j=1;j<=len;j++){
                var r=p.createRow(j);var d=month.atDay(j);int dow=d.getDayOfWeek().getValue();
                boolean holiday=demo&&j==1;
                write(r,0,d.toString());write(r,1,holiday?"1":"0");
                int[] need=holiday||dow==7?new int[]{3,2,3}:dow==6?new int[]{4,2,2}:new int[]{4,4,4};
                for(int l=0;l<3;l++)write(r,l+2,""+need[l]);
                if(demo&&j==13)write(r,5,"RN08");
                if(demo&&j==20)write(r,6,"RN09");
            }
            if(demo)try(var reader=new BufferedReader(new InputStreamReader(new ClassPathResource("example.tsv").getInputStream(),java.nio.charset.StandardCharsets.UTF_8))){
                for(String line:reader.lines().toList()){
                    Row r=s.createRow(s.getLastRowNum()+1);int j=0;
                    for(String c:line.split("\t"))write(r,j++,c);
                }
            }
            for(var sheet:List.of(s,p))for(Cell cell:sheet.getRow(0)){
                cell.setCellStyle(head);sheet.setColumnWidth(cell.getColumnIndex(),15*256);
            }
            wb.write(out);return out.toByteArray();
        }
    }
}
