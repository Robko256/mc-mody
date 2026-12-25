cd /tmp/st
NODE_PATH=$(npm root -g) node r.js e_rad:e:f:1800:900:k=rad e_veci:e:f:1800:640:k=veci e_nekro:e:a:900:800:k=nekro e_nekrot:e:b:900:800:k=nekrot e_dimen:e:d:900:800:k=dimen e_prizrak:e:f:900:800:k=prizrak e_architekt:e:b:900:800:k=architekt e_sudca:e:p:900:800:k=sudca e_supreme:e:p:900:800:k=supreme
python3 comp.py e_rad_f e_veci_f e_nekro_a e_nekrot_b e_dimen_d e_prizrak_f e_architekt_b e_sudca_p e_supreme_p
