package application;

import javafx.application.Application;
import javafx.beans.property.*;
import javafx.collections.*;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.sql.*;
import java.time.LocalDate;

public class StudentExchangeProgram extends Application {

    private static final String DB_USER = "root";
    private static final String DB_PASS = "Diva@1012";

    private static final String MYSQL_HOST = "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true";
    private static final String DB_NAME = "sep_tracker";
    private static final String DB_URL = "jdbc:mysql://localhost:3306/" + DB_NAME + "?useSSL=false&allowPublicKeyRetrieval=true";

    private ComboBox<Student> cbStudent;
    private ComboBox<University> cbUni;
    private TableView<Request> reqTable;

    static class DB {
        static {
            try { Class.forName("com.mysql.cj.jdbc.Driver"); }
            catch (Exception e) { throw new RuntimeException("MySQL Driver Not Found", e); }
        }

        public static void createDatabase() {
            try (Connection con = DriverManager.getConnection(MYSQL_HOST, DB_USER, DB_PASS);
                 Statement st = con.createStatement()) {
                st.executeUpdate("CREATE DATABASE IF NOT EXISTS " + DB_NAME +
                        " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;");
            } catch (SQLException e) { throw new RuntimeException("Database creation failed", e); }
        }

        public static Connection get() throws SQLException { return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS); }

        public static void initSchema() {
            createDatabase();

            String[] ddl = {
                    "CREATE TABLE IF NOT EXISTS students (" +
                            " id INT AUTO_INCREMENT PRIMARY KEY," +
                            " reg_no VARCHAR(32) UNIQUE NOT NULL," +
                            " name VARCHAR(100) NOT NULL," +
                            " email VARCHAR(120)," +
                            " department VARCHAR(80)," +
                            " cgpa DECIMAL(3,2) CHECK (cgpa BETWEEN 0 AND 10)" +
                            ")",

                    "CREATE TABLE IF NOT EXISTS universities (" +
                            " id INT AUTO_INCREMENT PRIMARY KEY," +
                            " name VARCHAR(150) NOT NULL," +
                            " country VARCHAR(80)," +
                            " contact_email VARCHAR(120)" +
                            ")",

                    "CREATE TABLE IF NOT EXISTS exchange_requests (" +
                            " id INT AUTO_INCREMENT PRIMARY KEY," +
                            " student_id INT NOT NULL," +
                            " university_id INT NOT NULL," +
                            " term VARCHAR(32) NOT NULL," +
                            " status ENUM('APPLIED','REVIEW','APPROVED','REJECTED','WITHDRAWN') DEFAULT 'APPLIED'," +
                            " submitted_on DATE DEFAULT (CURRENT_DATE)," +
                            " remarks TEXT," +
                            " FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE," +
                            " FOREIGN KEY (university_id) REFERENCES universities(id) ON DELETE RESTRICT" +
                            ")"
            };

            try (Connection c = get()) {
                for (String sql : ddl) try (Statement st = c.createStatement()) { st.execute(sql); }

                try (Statement st = c.createStatement();
                     ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM universities")) {
                    rs.next();
                    if (rs.getInt(1) == 0) {
                        try (PreparedStatement ps = c.prepareStatement(
                                "INSERT INTO universities(name,country,contact_email) VALUES (?,?,?),(?,?,?)")) {
                            ps.setString(1,"TU Munich"); ps.setString(2,"Germany"); ps.setString(3,"int@tum.de");
                            ps.setString(4,"NUS"); ps.setString(5,"Singapore"); ps.setString(6,"global@nus.edu.sg");
                            ps.executeUpdate();
                        }
                    }
                }
            } catch (SQLException e) { throw new RuntimeException("Schema Init Failed", e); }

            System.out.println("Connected to Database Successfully!");
        }
    }

    public static class Student {
        private final IntegerProperty id = new SimpleIntegerProperty();
        private final StringProperty reg = new SimpleStringProperty();
        private final StringProperty name = new SimpleStringProperty();
        private final StringProperty email = new SimpleStringProperty();
        private final StringProperty dept = new SimpleStringProperty();
        private final DoubleProperty cgpa = new SimpleDoubleProperty();
        public Student(int i,String r,String n,String e,String d,double c){
            id.set(i); reg.set(r); name.set(n); email.set(e); dept.set(d); cgpa.set(c);
        }
        public int getId(){return id.get();}
        public String getReg(){return reg.get();}
        public String getName(){return name.get();}
        public String getEmail(){return email.get();}
        public String getDept(){return dept.get();}
        public double getCgpa(){return cgpa.get();}
        @Override public String toString(){ return getReg()+" - "+getName(); }
    }

    public static class University {
        private final int id; private final String name;
        public University(int id,String name){this.id=id;this.name=name;}
        public int getId(){ return id; }
        @Override public String toString(){return name;}
    }

    public static class Request {
        int id; String student; String uni; String term; String status; LocalDate date; String remarks;
        public Request(int i,String s,String u,String t,String st,LocalDate d,String r){
            id=i; student=s; uni=u; term=t; status=st; date=d; remarks=r;
        }
        public int getId(){return id;}
        public String getStudent(){return student;}
        public String getUni(){return uni;}
        public String getTerm(){return term;}
        public String getStatus(){return status;}
        public LocalDate getDate(){return date;}
        public String getRemarks(){return remarks;}
    }

    @Override
    public void start(Stage stage) {
        DB.initSchema();

        TabPane tabs = new TabPane();
        tabs.getTabs().add(studentsTab());
        tabs.getTabs().add(requestsTab());

        stage.setScene(new Scene(tabs, 1000, 600));
        stage.setTitle("Student Exchange Program Tracker");
        stage.show();
    }

    private Tab studentsTab() {
        Tab t = new Tab("Students");
        t.setClosable(false);

        TableView<Student> table = new TableView<>(loadStudents());
        table.getColumns().add(col("ID","id",50));
        table.getColumns().add(col("Reg No","reg",120));
        table.getColumns().add(col("Name","name",180));
        table.getColumns().add(col("Email","email",180));
        table.getColumns().add(col("Dept","dept",120));
        table.getColumns().add(col("CGPA","cgpa",80));

        TextField r=new TextField(),n=new TextField(),e=new TextField(),d=new TextField(),c=new TextField();
        r.setPromptText("Reg No"); n.setPromptText("Name"); e.setPromptText("Email");
        d.setPromptText("Department"); c.setPromptText("CGPA");

        Button add = new Button("Add");
        add.setOnAction(x -> {
            if(r.getText().isEmpty()||n.getText().isEmpty()){ info("Enter RegNo & Name"); return; }
            try(Connection con=DB.get(); PreparedStatement ps=con.prepareStatement(
                    "INSERT INTO students(reg_no,name,email,department,cgpa) VALUES(?,?,?,?,?)")){
                ps.setString(1,r.getText()); ps.setString(2,n.getText());
                ps.setString(3,e.getText()); ps.setString(4,d.getText());
                ps.setDouble(5,c.getText().isEmpty()?0:Double.parseDouble(c.getText()));
                ps.executeUpdate();
                table.setItems(loadStudents());
                if(cbStudent!=null) cbStudent.setItems(loadStudents());
                r.clear();n.clear();e.clear();d.clear();c.clear();
            }catch(Exception ex){ error(ex.getMessage()); }
        });

        HBox form=new HBox(10,r,n,e,d,c,add);
        form.setPadding(new Insets(10));
        t.setContent(new VBox(10,table,form));
        return t;
    }

    private Tab requestsTab(){
        Tab t=new Tab("Exchange Requests");
        t.setClosable(false);

        cbStudent = new ComboBox<>(loadStudents());
        cbStudent.setPromptText("Select Student");

        cbUni = new ComboBox<>(loadUnis());
        cbUni.setPromptText("Select University");

        TextField term = new TextField(); term.setPromptText("Term");
        ComboBox<String> st = new ComboBox<>(FXCollections.observableArrayList("APPLIED","REVIEW","APPROVED","REJECTED","WITHDRAWN"));
        st.setPromptText("Status");
        DatePicker date = new DatePicker(LocalDate.now());
        TextField rem = new TextField(); rem.setPromptText("Remarks");

        Button add=new Button("Create");
        add.setOnAction(e->{
            try(Connection c=DB.get(); PreparedStatement ps=c.prepareStatement(
                    "INSERT INTO exchange_requests(student_id,university_id,term,status,submitted_on,remarks) VALUES(?,?,?,?,?,?)")){
                ps.setInt(1,cbStudent.getValue().getId());
                ps.setInt(2,cbUni.getValue().getId());
                ps.setString(3,term.getText());
                ps.setString(4,st.getValue());
                ps.setDate(5,Date.valueOf(date.getValue()));
                ps.setString(6,rem.getText());
                ps.executeUpdate();
                reqTable.setItems(loadRequests());
            }catch(Exception ex){error(ex.getMessage());}
        });

        // ✅ DELETE feature added correctly (nothing else changed)
        Button delete = new Button("Delete");
        delete.setOnAction(e -> {
            Request sel = reqTable.getSelectionModel().getSelectedItem();
            if (sel == null) { info("Select a record to delete"); return; }
            try (Connection c = DB.get();
                 PreparedStatement ps = c.prepareStatement("DELETE FROM exchange_requests WHERE id=?")){
                ps.setInt(1, sel.getId());
                ps.executeUpdate();
                reqTable.setItems(loadRequests());
                info("Record Deleted");
            } catch (Exception ex) { error(ex.getMessage()); }
        });

        reqTable = new TableView<>(loadRequests());
        reqTable.getColumns().add(col("ID","id",50));
        reqTable.getColumns().add(col("Student","student",180));
        reqTable.getColumns().add(col("University","uni",150));
        reqTable.getColumns().add(col("Term","term",120));
        reqTable.getColumns().add(col("Status","status",120));
        reqTable.getColumns().add(col("Date","date",120));
        reqTable.getColumns().add(col("Remarks","remarks",200));

        HBox form=new HBox(8,cbStudent,cbUni,term,st,date,rem,add,delete);
        form.setPadding(new Insets(10));
        t.setContent(new VBox(10,form,reqTable));
        return t;
    }

    private TableColumn col(String name,String prop,int w){
        TableColumn c=new TableColumn(name);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setPrefWidth(w);
        return c;
    }

    private ObservableList<Student> loadStudents(){
        ObservableList<Student> list=FXCollections.observableArrayList();
        try(Connection c=DB.get(); ResultSet rs=c.createStatement().executeQuery("SELECT * FROM students")){
            while(rs.next())
                list.add(new Student(
                        rs.getInt("id"),rs.getString("reg_no"),rs.getString("name"),
                        rs.getString("email"),rs.getString("department"),rs.getDouble("cgpa")));
        }catch(Exception ignored){}
        return list;
    }

    private ObservableList<University> loadUnis(){
        ObservableList<University> list=FXCollections.observableArrayList();
        try(Connection c=DB.get(); ResultSet rs=c.createStatement().executeQuery("SELECT * FROM universities")){
            while(rs.next()) list.add(new University(rs.getInt("id"),rs.getString("name")));
        }catch(Exception ignored){}
        return list;
    }

    private ObservableList<Request> loadRequests(){
        ObservableList<Request> list=FXCollections.observableArrayList();
        try(Connection c=DB.get(); ResultSet rs=c.createStatement().executeQuery(
                "SELECT er.id,s.name,u.name,er.term,er.status,er.submitted_on,er.remarks FROM exchange_requests er JOIN students s ON er.student_id=s.id JOIN universities u ON er.university_id=u.id")){
            while(rs.next())
                list.add(new Request(rs.getInt(1),rs.getString(2),rs.getString(3),
                        rs.getString(4),rs.getString(5),rs.getDate(6).toLocalDate(),rs.getString(7)));
        }catch(Exception ignored){}
        return list;
    }

    private void info(String msg){ new Alert(Alert.AlertType.INFORMATION,msg).show(); }
    private void error(String msg){ new Alert(Alert.AlertType.ERROR,msg).show(); }

    public static void main(String[] args) { launch(); }
}
