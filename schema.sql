create table comptes(email text primary key, nom text not null, profil text not null, empreinte text not null, actif boolean default true);
create table lots(id int primary key, nom text not null, prix numeric(14,2) check(prix>0), stock int check(stock>=0), expiration date not null, categorie text default 'Divers', fournisseur text default 'À définir', telephone text default '-');
create table reservations(id serial primary key, client text references comptes,lot int references lots,q int check(q>0),statut text default 'Active');
create table commandes(id serial primary key, lot int references lots,q int check(q>0), fournisseur text,statut text default 'En attente');
create table ventes(id serial primary key, jour date default current_date,vendeur text references comptes,client text references comptes);
create table lignes(vente int references ventes,lot int references lots,nom text,q int check(q>0),prix numeric(14,2),primary key(vente,lot));
create view catalogue as select l.id,l.nom,l.prix,l.stock,l.stock-coalesce(sum(r.q),0) disponible,l.expiration,l.categorie,l.fournisseur,l.telephone from lots l left join reservations r on l.id=r.lot and r.statut='Active' group by l.id;
create view historique as select v.id,v.jour,v.vendeur,v.client,string_agg(l.nom||' × '||l.q,', ') articles,sum(l.prix*l.q) total from ventes v join lignes l on l.vente=v.id group by v.id;
