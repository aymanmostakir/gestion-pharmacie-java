import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.PBEKeySpec;

abstract class Utilisateur {
    final String nom, email, empreinte;
    Utilisateur(String nom,String email,String empreinte) {
        this.nom=nom; this.email=email; this.empreinte=empreinte;
    }
    String role(){return getClass().getSimpleName();}
    static Utilisateur creer(String role,String nom,String email,String hash){
        if(!email.matches("[^@\\s]+@[^@\\s]+")) throw new IllegalArgumentException("Adresse invalide");
        return switch(role){
            case "Administrateur" -> new Administrateur(nom,email,hash);
            case "Pharmacien" -> new Pharmacien(nom,email,hash);
            case "Client" -> new Client(nom,email,hash);
            default -> throw new IllegalArgumentException("Rôle inconnu");
        };
    }
    static String hash(String secret){
        byte[] sel=new byte[16];
        new SecureRandom().nextBytes(sel);
        return Base64.getEncoder().encodeToString(sel)+":"+derive(secret,sel);
    }
    private static String derive(String secret,byte[] sel){
        try{
            var spec=new PBEKeySpec(secret.toCharArray(),sel,600000,256);
            return Base64.getEncoder().encodeToString(
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());
        }catch(GeneralSecurityException e){throw new IllegalStateException(e);}
    }
    boolean seConnecter(String secret){
        String[] parts=empreinte.split(":");
        return parts[1].equals(derive(secret,Base64.getDecoder().decode(parts[0])));
    }
}
class Administrateur extends Utilisateur { Administrateur(String n,String e,String h){super(n,e,h);} }
class Pharmacien extends Utilisateur { Pharmacien(String n,String e,String h){super(n,e,h);} }
class Client extends Utilisateur { Client(String n,String e,String h){super(n,e,h);} }
record Fournisseur(String nom,String telephone){}
record Categorie(String nom){}
record Fiche(Categorie categorie,Fournisseur fournisseur){}
record Reservation(int id,String client,int lot,int quantite,String statut){}
record Commande(int id,int lot,int quantite,String fournisseur,String statut){}
record LigneVente(int lot,String nom,int quantite,BigDecimal prix){
    BigDecimal sousTotal(){return prix.multiply(BigDecimal.valueOf(quantite));}
}
record Vente(int id, LocalDate date,String vendeur,String client,List<LigneVente> lignes){
    BigDecimal total(){return lignes.stream().map(LigneVente::sousTotal).reduce(BigDecimal.ZERO,BigDecimal::add);}
    String recu(){
        var s=new StringBuilder("Vente "+id+" • "+date+"\n"+vendeur+" → "+client+"\n");
        lignes.forEach(l->s.append("\n"+l.nom()+"   "+l.quantite()+" × "+l.prix()+" = "+l.sousTotal()));
        return s+"\n\nTotal    "+total();
    }
}
