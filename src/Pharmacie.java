import java.sql.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDate;

class Pharmacie {
    static final String URL="jdbc:postgresql://127.0.0.1:55432/";
    static String cle(String fichier)throws IOException{return Files.readString(Path.of("localdb",fichier)).strip();}
    Connection ouvrir()throws Exception{return DriverManager.getConnection(URL+"pharmacie","pharma",cle("app"));}
    Utilisateur utilisateur;
    boolean admin(){return utilisateur instanceof Administrateur;}
    boolean pro(){return admin() || utilisateur instanceof Pharmacien;}
    static void check(boolean ok,String message){if(!ok) throw new IllegalArgumentException(message);}
    static PreparedStatement requete(Connection c,String sql,Object... args)throws SQLException{
        var p=c.prepareStatement(sql);
        for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);
        return p;
    }
    static int exec(Connection c,String sql,Object... args)throws SQLException{
        try(var p=requete(c,sql,args)){return p.executeUpdate();}
    }
    static List<String[]> lire(Connection c,String sql,Object... args)throws SQLException{
        List<String[]> liste=new ArrayList<>();
        try(var p=requete(c,sql,args);var r=p.executeQuery()){
            while(r.next()){
                String[] ligne=new String[r.getMetaData().getColumnCount()];
                for(int i=0;i<ligne.length;i++)ligne[i]=r.getString(i+1);
                liste.add(ligne);
            }
        }
        return liste;
    }
    interface Operation{void appliquer(Connection c)throws Exception;}
    void transaction(Operation op)throws Exception{
        try(var c=ouvrir()){
            c.setAutoCommit(false);
            try{op.appliquer(c);c.commit();}
            catch(Exception e){c.rollback();throw e;}
        }
    }
    void initialiser()throws Exception{
        try(var c=DriverManager.getConnection(URL+"postgres","postgres",cle("admin"))){
            String secret=cle("app");
            check(secret.matches("[0-9a-f]{32}"),"Clé incorrecte");
            if(lire(c,"select 1 from pg_roles where rolname='pharma'").isEmpty())
                exec(c,"create role pharma login password '"+secret+"'");
            if(lire(c,"select 1 from pg_database where datname='pharmacie'").isEmpty())
                exec(c,"create database pharmacie owner pharma");
        }
        transaction(c->{
            if(!lire(c,"select 1 from information_schema.tables where table_schema='public' and table_name='lots'").isEmpty())return;
            for(String sql:Files.readString(Path.of("schema.sql")).split(";"))if(!sql.isBlank())exec(c,sql);
            try(var flux=new FileInputStream("data/stock.csv");var reader=new BufferedReader(new InputStreamReader(flux,java.nio.charset.StandardCharsets.UTF_8))){
                for(var m:reader.lines().filter(s->!s.isBlank()).map(Medicament::lire).toList())
                    exec(c,"insert into lots(id,nom,prix,stock,expiration) values(?,?,?,?,?)",m.id(),m.nom(),m.prix(),m.stock(),m.expiration());
            }
            for(String role:List.of("Administrateur","Pharmacien","Client")){
                String login=role.equals("Administrateur")?"admin":role.toLowerCase(Locale.ROOT);
                exec(c,"insert into comptes values(?,?,?,?)",login+"@pharma.test",role,role,Utilisateur.hash(login+"123"));
            }
        });
    }
    void connecter(String email,String secret)throws Exception{
        utilisateur=null;
        try(var c=ouvrir()){
            var rows=lire(c,"select nom,profil,empreinte from comptes where email=? and actif",email);
            check(!rows.isEmpty(),"Identifiants incorrects");
            var a=rows.get(0);
            var u=Utilisateur.creer(a[1],a[0],email,a[2]);
            check(u.seConnecter(secret),"Identifiants incorrects");
            utilisateur=u;
        }
    }
    void exporter()throws Exception{
        try(var c=ouvrir()){
            var lignes=lire(c,"select id,nom,prix,stock,expiration from lots order by id");
            try(var out=new FileOutputStream("data/sauvegarde.csv");var w=new PrintWriter(out,false,java.nio.charset.StandardCharsets.UTF_8)){
                lignes.forEach(l->w.println(String.join(";",l)));
                if(w.checkError())throw new IOException("Export impossible");
            }
        }
    }
    Medicament verifier(Connection c,int lot,int q)throws Exception{
        var rows=lire(c,"select id,nom,prix,stock,expiration from lots where id=? for update",lot);
        check(!rows.isEmpty(),"Lot inconnu");
        var m=Medicament.lire(String.join(";",rows.get(0)));
        check(!m.estPerime(),"Lot périmé");
        int reserve=Integer.parseInt(lire(c,"select coalesce(sum(q),0) from reservations where lot=? and statut='Active'",lot).get(0)[0]);
        check(q>0 && q<=m.stock()-reserve,"Quantité indisponible");
        return m;
    }
    void reserver(int lot,int q)throws Exception{
        check(utilisateur instanceof Client,"Accès refusé");
        transaction(c->{verifier(c,lot,q);exec(c,"insert into reservations(client,lot,q) values(?,?,?)",utilisateur.email,lot,q);});
    }
    Vente vendre(String client,Map<Integer,Integer> panier,int retrait)throws Exception{
        check(pro() && !panier.isEmpty(),"Vente impossible");
        try(var c=ouvrir()){
            c.setAutoCommit(false);
            try{
                if(client!=null)check(!lire(c,"select 1 from comptes where email=? and profil='Client' and actif",client).isEmpty(),"Client inconnu");
                if(retrait>0){
                    check(utilisateur instanceof Pharmacien && panier.size()==1,"Retrait invalide");
                    int lot=panier.keySet().iterator().next();
                    check(exec(c,"update reservations set statut='Retirée' where id=? and lot=? and q=? and client=? and statut='Active'",retrait,lot,panier.get(lot),client)==1,"Réservation indisponible");
                }
                var lignes=new ArrayList<LigneVente>();
                for(var e:new TreeMap<>(panier).entrySet()){
                    var m=verifier(c,e.getKey(),e.getValue());
                    lignes.add(new LigneVente(m.id(),m.nom(),e.getValue(),m.prix()));
                }
                int id=Integer.parseInt(lire(c,"insert into ventes(vendeur,client) values(?,?) returning id",utilisateur.email,client).get(0)[0]);
                for(var l:lignes){
                    exec(c,"insert into lignes values(?,?,?,?,?)",id,l.lot(),l.nom(),l.quantite(),l.prix());
                    exec(c,"update lots set stock=stock-? where id=?",l.quantite(),l.lot());
                }
                c.commit();
                return new Vente(id,LocalDate.now(),utilisateur.email,client==null?"Comptoir":client,lignes);
            }catch(Exception e){c.rollback();throw e;}
        }
    }
}
