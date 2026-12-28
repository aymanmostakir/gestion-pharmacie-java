import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

public class Main {
    final Pharmacie p=new Pharmacie();
    final Scanner clavier=new Scanner(System.in);
    final Map<String,Tache> actions=new LinkedHashMap<>();
    List<String[]> rows;
    String[] ligne;
    String filtre="";
    interface Tache { void faire() throws Exception; }
    void action(String nom,Tache t){actions.put(nom,t);}
    String saisir(String label){
        String s;
        if(label.equals("Mot de passe") && System.console()!=null){
            char[] secret=System.console().readPassword("Mot de passe > ");
            if(secret==null)throw new NoSuchElementException();
            s=new String(secret);
            Arrays.fill(secret,' ');
        }else{
            System.out.print(label+" > ");
            s=clavier.nextLine().strip();
        }
        if(s.equals("/retour"))throw new CancellationException();
        return s;
    }
    String[] formulaire(String titre,String labels,String... valeurs){
        System.out.println(titre);
        String[] noms=labels.split(";"), resultat=new String[noms.length];
        for(int i=0;i<noms.length;i++){
            String def=i<valeurs.length && valeurs[i]!=null?valeurs[i]:"";
            String s=saisir(noms[i]+(def.isEmpty()?"":" ["+def+"]"));
            resultat[i]=s.isEmpty()?def:s;
            Pharmacie.check(!resultat[i].isBlank()&&!resultat[i].contains(";"),"Saisie invalide");
        }
        return resultat;
    }
    int menu(List<String> items,String retour){
        for(int i=0;i<items.size();i++) System.out.println((i+1)+". "+items.get(i));
        System.out.println("0. "+retour);
        int choix=Integer.parseInt(saisir("Choix"));
        Pharmacie.check(choix>=0 && choix<=items.size(),"Choix inconnu");
        return choix;
    }
    void demarrer()throws Exception{
        p.initialiser();
        var fond=Executors.newSingleThreadScheduledExecutor();
        fond.scheduleWithFixedDelay(()->{
            try{p.exporter();}catch(Exception e){System.err.println(e.getMessage());}
        },0,10,TimeUnit.SECONDS);
        try{
            while(true){
                try{
                    if(p.utilisateur==null){
                        System.out.println("\nPHARMACIE | Connexion   •   /retour pour annuler une saisie");
                        String email=saisir("Email (0 pour quitter)");
                        if(email.equals("0"))return;
                        p.connecter(email,saisir("Mot de passe"));
                    }
                    var pages=new ArrayList<>(List.of("Catalogue",p.pro()?"Ventes":"Mes achats"));
                    if(!p.admin())pages.add("Réservations");
                    if(p.pro())pages.add("Alertes");
                    if(p.admin())pages.addAll(List.of("Utilisateurs","Commandes","Statistiques"));
                    System.out.println("\n"+p.utilisateur.nom+" | "+p.utilisateur.role());
                    int choix=menu(pages,"Déconnexion");
                    if(choix==0)p.utilisateur=null;
                    else consulter(pages.get(choix-1));
                }catch(NoSuchElementException e){return;}
                catch(CancellationException e){System.out.println("Annulé");}
                catch(Exception e){System.out.println("Erreur : "+e.getMessage());}
            }
        }finally{fond.shutdown();}
    }
    void consulter(String page)throws Exception{
        filtre="";
        while(true){
            actions.clear();
            ligne=null;
            System.out.println("\n--- "+page+" ---");
            actualiser(page);
            action("Rechercher (vide pour tout afficher)",()->filtre=saisir("Recherche").toLowerCase(Locale.ROOT));
            int choix=menu(new ArrayList<>(actions.keySet()),"Retour");
            if(choix==0)return;
            new ArrayList<>(actions.values()).get(choix-1).faire();
            System.out.println("OK");
        }
    }
    String[] selection(){
        if(ligne==null){
            String cle=saisir("Identifiant de la première colonne");
            ligne=rows.stream().filter(r->r[0].equals(cle)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("Ligne inconnue"));
        }
        return ligne;
    }
    int id(){return Integer.parseInt(selection()[0]);}
    int quantite(){
        int q=Integer.parseInt(saisir("Quantité"));
        Pharmacie.check(q>0,"Quantité positive requise");
        return q;
    }
    void afficher(String titres,String sql,Object... args)throws Exception{
        try(var c=p.ouvrir()){
            rows=Pharmacie.lire(c,sql,args).stream()
                .filter(r->String.join(" ",r).toLowerCase(Locale.ROOT).contains(filtre)).toList();
            System.out.println(titres.replace(";"," | "));
            rows.forEach(r->System.out.println(String.join(" | ",r)));
            System.out.println(rows.size()+" résultat(s)\n");
        }
    }
    void actualiser(String page)throws Exception{
        switch(page){
            case "Catalogue","Alertes" -> {
                String condition=!p.pro()?" where expiration>=current_date":page.equals("Alertes")?" where disponible<=5 or expiration<=current_date+30":"";
                afficher("Lot;Nom;Prix;Stock;Disponible;Expiration;Catégorie;Fournisseur;Téléphone","select * from catalogue"+condition+" order by nom");
                if(p.pro()){
                    action("Ajouter un lot",()->fiche(false));
                    action("Modifier",()->fiche(true));
                    action("Réapprovisionner",()->{
                        int lot=id(),q=quantite();
                        p.transaction(c->Pharmacie.exec(c,"update lots set stock=stock+? where id=?",q,lot));
                    });
                    action("Nouvelle vente",this::vente);
                    if(p.admin())action("Commander",()->{
                        int lot=id(),q=quantite();
                        p.transaction(c->Pharmacie.exec(c,"insert into commandes(lot,q,fournisseur) select id,?,fournisseur from lots where id=?",q,lot));
                    });
                }else action("Réserver",()->p.reserver(id(),quantite()));
            }
            case "Ventes","Mes achats" -> {
                String sql="select * from historique";
                if(p.pro())afficher("N°;Date;Vendeur;Client;Articles;Total",sql+" order by id desc");
                else afficher("N°;Date;Vendeur;Client;Articles;Total",sql+" where client=? order by id desc",p.utilisateur.email);
            }
            case "Réservations" -> {
                String sql="select r.id,client,lot,q,statut,nom from reservations r join lots l on lot=l.id";
                String titres="N°;Client;Lot;Quantité;Statut;Article";
                if(p.pro())afficher(titres,sql);
                else afficher(titres,sql+" where client=?",p.utilisateur.email);
                action("Annuler la réservation",()->{
                    int ref=id();
                    p.transaction(c->Pharmacie.check(Pharmacie.exec(c,"update reservations set statut='Annulée' where id=? and statut='Active' and (client=? or ?)",ref,p.utilisateur.email,p.pro())==1,"Déjà traitée"));
                });
                if(p.pro())action("Encaisser le retrait",()->{
                    var r=selection();
                    recu(p.vendre(r[1],Map.of(Integer.parseInt(r[2]),Integer.parseInt(r[3])),id()));
                });
            }
            case "Commandes" -> {
                afficher("N°;Lot;Quantité;Fournisseur;Statut","select * from commandes order by id desc");
                action("Réceptionner",()->{
                    int ref=id();
                    p.transaction(c->Pharmacie.check(Pharmacie.exec(c,"with rec as (update commandes set statut='Reçue' where id=? and statut='En attente' returning lot,q) update lots set stock=stock+rec.q from rec where lots.id=rec.lot",ref)==1,"Déjà reçue"));
                });
            }
            case "Utilisateurs" -> {
                afficher("Email;Nom;Rôle;Actif","select email,nom,profil,actif from comptes order by nom");
                action("Créer un compte",()->{
                    var a=formulaire("Compte","Nom;Email;Rôle;Mot de passe","","","Client");
                    var u=Utilisateur.creer(a[2],a[0],a[1],Utilisateur.hash(a[3]));
                    p.transaction(c->Pharmacie.exec(c,"insert into comptes values(?,?,?,?)",u.email,u.nom,u.role(),u.empreinte));
                });
                action("Activer / désactiver",()->{
                    String email=selection()[0];
                    Pharmacie.check(!email.equals(p.utilisateur.email),"Compte en cours d’utilisation");
                    p.transaction(c->Pharmacie.exec(c,"update comptes set actif=not actif where email=?",email));
                });
            }
            case "Statistiques" -> afficher("Jour;Ventes;Chiffre d’affaires;Panier moyen","select jour,count(*),sum(total),round(avg(total),2) from historique group by jour order by jour desc");
        }
        
    }
    void fiche(boolean edit)throws Exception{
        String[] r=edit?selection():new String[9];
        var a=formulaire("Fiche du lot","ID;Nom;Prix;Stock;Expiration AAAA-MM-JJ;Catégorie;Fournisseur;Téléphone",r[0],r[1],r[2],r[3],r[5],r[6],r[7],r[8]);
        var m=new Medicament(Integer.parseInt(a[0]),a[1],new BigDecimal(a[2].replace(',','.')),Integer.parseInt(a[3]),LocalDate.parse(a[4]));
        String sql="insert into lots(nom,prix,stock,expiration,categorie,fournisseur,telephone,id) values(?,?,?,?,?,?,?,?)";
        if(edit){
            Pharmacie.check(m.id()==id() && m.stock()==Integer.parseInt(r[3]),"ID et stock fixes. Utilisez Réapprovisionner pour ajouter du stock.");
            sql="update lots set nom=?,prix=?,stock=?,expiration=?,categorie=?,fournisseur=?,telephone=? where id=? and stock="+m.stock();
        }
        String query=sql;
        p.transaction(c->Pharmacie.check(Pharmacie.exec(c,query,m.nom(),m.prix(),m.stock(),m.expiration(),a[5],a[6],a[7],m.id())==1,"Actualisez le catalogue"));
    }
    void vente()throws Exception{
        var panier=new TreeMap<Integer,Integer>();
        String lot="";
        do{
            var a=formulaire("Panier "+panier,"ID du lot;Quantité",lot,"1");
            int q=Integer.parseInt(a[1]);
            Pharmacie.check(q>0,"Quantité incorrecte");
            panier.merge(Integer.parseInt(a[0]),q,Math::addExact);lot="";
        }while(saisir("Ajouter un article ? (o/n)").equalsIgnoreCase("o"));
        String client=formulaire("Valider la vente "+panier,"Email client ou - pour vente libre","-")[0];
        recu(p.vendre(client.equals("-")?null:client,panier,0));
    }
    void recu(Vente v){System.out.println(v.recu());}
    public static void main(String[] args)throws Exception{new Main().demarrer();}
}
