import type { PlantCategory } from '../../types';
import type { PlantLook } from './look';

const RED = '#e5533d';
const PINK = '#f28ab2';
const WHITE = '#f8f5ee';
const YELLOW = '#f7c948';
const LILAC = '#a98bd6';
const ORANGE = '#f0913a';
const BLUE = '#7fa6e0';
const PURPLE = '#8a5cc7';
const MAGENTA = '#d0457f';
const CORAL = '#f27a6b';

/** Katalogdaki her türün çizim tarifi (tür kısa adına göre). Her tarif benzersizdir; test bunu denetler. */
export const speciesLooks: Record<string, PlantLook> = {
  feslegen: { form: 'stems', color: 'green', leaf: 'oval', leafSize: 1.1, pot: { color: 'terracotta' } },
  nane: { form: 'stems', color: 'lime', leaf: 'lance', count: 4, height: 0.85, pot: { color: 'sage' } },
  biberiye: { form: 'stems', color: 'silver', leaf: 'needle', count: 3, height: 1.05, leafSize: 0.8, pot: { color: 'sand' } },
  maydanoz: { form: 'fern', color: 'lime', count: 7, height: 0.75, leafSize: 0.8, pot: { color: 'terracotta', shape: 'bowl' } },
  lavanta: { form: 'straps', color: 'silver', count: 8, height: 0.7, leafSize: 0.6, bloom: { shape: 'spike', color: LILAC }, bloomCount: 3, pot: { color: 'cream' } },
  domates: { form: 'stems', color: 'green', leaf: 'oval', count: 2, height: 1.1, fruit: { shape: 'round', color: RED, size: 6 }, pot: { color: 'terracotta', shape: 'tall' } },
  cilek: { form: 'rosette', dome: true, color: 'green', leaf: 'oval', count: 7, leafSize: 1.05, fruit: { shape: 'heart', color: RED }, fruitCount: 2, pot: { color: 'cream', shape: 'bowl' } },
  monstera: { form: 'petioles', color: 'deep', leaf: 'split', count: 4, leafSize: 1.15, pot: { color: 'cream' } },
  'salon-sarmasigi': { form: 'trailing', color: 'gold', leaf: 'heart', pattern: 'center', pot: { color: 'cream', shape: 'hanging' } },
  'pasa-kilici': { form: 'swords', color: 'deep', leaf: 'lance', pattern: 'bands', count: 5, pot: { color: 'charcoal', shape: 'tall' } },
  zamia: { form: 'stalk', color: 'deep', leaf: 'oval', stalks: 3, count: 6, leafSize: 0.75, height: 0.9, pot: { color: 'charcoal' } },
  'baris-cicegi': { form: 'petioles', color: 'deep', leaf: 'lance', count: 5, bloom: { shape: 'spathe', color: WHITE, center: '#f2e6a6' }, pot: { color: 'slate' } },
  kaucuk: { form: 'stalk', color: 'deep', leaf: 'oval', count: 6, leafSize: 1.1, trunk: true, pot: { color: 'terracotta', shape: 'tall' } },
  'keman-yaprakli-incir': { form: 'stalk', color: 'green', leaf: 'round', count: 4, leafSize: 1.55, trunk: true, height: 1.05, pot: { color: 'cream', shape: 'tall' } },
  'aloe-vera': { form: 'rosette', color: 'blue', leaf: 'fleshy', count: 7, spread: 42, height: 1.1, pattern: 'spots', pot: { color: 'sand' } },
  kaktus: { form: 'column', color: 'green', count: 2, bloom: { shape: 'daisy', color: PINK }, bloomCount: 1, pot: { color: 'sand' } },
  yesim: { form: 'jade', color: 'green', trunk: true, pot: { color: 'sand', shape: 'bowl' } },
  orkide: { form: 'orchid', color: 'deep', bloom: { shape: 'orchid', color: '#e9a6d0', center: YELLOW }, pot: { color: 'cream', shape: 'tall' } },
  'ataturk-cicegi': { form: 'stems', color: 'deep', leaf: 'oval', count: 3, height: 0.8, leafSize: 1.2, bloom: { shape: 'bract', color: '#d8333a', center: YELLOW, size: 1.3 }, pot: { color: 'mustard' } },
  sardunya: { form: 'stems', color: 'green', leaf: 'round', count: 3, height: 0.9, bloom: { shape: 'pom', color: RED }, pot: { color: 'terracotta' } },
  begonya: { form: 'stems', color: 'red', leaf: 'heart', pattern: 'spots', count: 2, height: 0.85, leafSize: 1.6, bloom: { shape: 'pom', color: '#f6a1b0', size: 0.7 }, pot: { color: 'plum' } },
  'afrika-menekesi': { form: 'rosette', dome: true, color: 'deep', leaf: 'round', count: 8, bloom: { shape: 'star', color: '#8a5cc7' }, pot: { color: 'plum', shape: 'bowl' } },
  'kurdele-cicegi': { form: 'straps', color: 'green', pattern: 'center', count: 9, spread: 40, height: 0.85, pot: { color: 'slate', shape: 'hanging' } },
  egrelti: { form: 'fern', color: 'green', count: 7, pot: { color: 'slate' } },
  kalatea: { form: 'petioles', color: 'green', leaf: 'oval', pattern: 'stripes', count: 5, leafSize: 1.05, pot: { color: 'mustard' } },
  'areka-palmiyesi': { form: 'palm', color: 'lime', count: 5, pot: { color: 'cream', shape: 'tall' } },
  limon: { form: 'tree', color: 'deep', leaf: 'oval', fruit: { shape: 'round', color: '#f5d33f', size: 5 }, fruitCount: 3, pot: { color: 'terracotta' } },
  zeytin: { form: 'tree', color: 'silver', leaf: 'lance', fruit: { shape: 'round', color: '#4d4a3a', size: 2.6 }, fruitCount: 4, pot: { color: 'charcoal' } },
  gul: { form: 'stems', color: 'deep', leaf: 'oval', count: 3, height: 1.05, leafSize: 0.85, bloom: { shape: 'rose', color: '#e03a55' }, pot: { color: 'terracotta', shape: 'tall' } },
  ortanca: { form: 'stems', color: 'green', leaf: 'oval', count: 3, height: 0.8, leafSize: 1.3, bloom: { shape: 'pom', color: BLUE, size: 1.5 }, pot: { color: 'slate', shape: 'bowl' } },
  ekeverya: { form: 'rosette', dome: true, color: 'blue', leaf: 'fleshy', count: 11, leafSize: 0.95, pot: { color: 'sand', shape: 'bowl' } },
  difenbahya: { form: 'stalk', color: 'green', leaf: 'oval', pattern: 'center', count: 5, leafSize: 1.55, pot: { color: 'sage' } },

  // --- V13 ile eklenen türler ---
  // Aromatik bitkiler
  kekik: { form: 'stems', color: 'deep', leaf: 'round', leafSize: 0.7, count: 5, height: 0.85, pot: { color: 'cream', shape: 'bowl' } },
  adacayi: { form: 'stems', color: 'silver', leaf: 'oval', leafSize: 1.2, count: 3, height: 0.8, pot: { color: 'terracotta' } },
  kisnis: { form: 'stems', color: 'lime', leaf: 'round', leafSize: 0.8, count: 4, height: 0.75, pot: { color: 'slate' } },
  dereotu: { form: 'fern', color: 'green', count: 5, height: 1.05, leafSize: 0.55, pot: { color: 'sand' } },
  oregano: { form: 'stems', color: 'green', leaf: 'round', leafSize: 0.75, count: 4, height: 0.65, bloom: { shape: 'pom', color: PINK, size: 0.6 }, pot: { color: 'terracotta', shape: 'bowl' } },
  melisa: { form: 'stems', color: 'lime', leaf: 'heart', count: 3, height: 0.8, pot: { color: 'cream' } },
  'frenk-sogani': { form: 'straps', color: 'deep', count: 9, height: 0.8, spread: 12, leafSize: 0.7, bloom: { shape: 'pom', color: LILAC }, bloomCount: 2, pot: { color: 'terracotta' } },
  'limon-otu': { form: 'straps', color: 'lime', count: 9, height: 1.1, spread: 45, leafSize: 0.8, pot: { color: 'sand', shape: 'tall' } },
  papatya: { form: 'stems', color: 'green', leaf: 'lance', leafSize: 0.6, count: 3, bloom: { shape: 'daisy', color: WHITE, center: YELLOW }, pot: { color: 'sage' } },
  // Sebzeler
  biber: { form: 'stems', color: 'deep', leaf: 'oval', count: 2, fruit: { shape: 'long', color: '#d9382e' }, pot: { color: 'mustard' } },
  patlican: { form: 'stems', color: 'green', leaf: 'oval', leafSize: 1.3, count: 2, fruit: { shape: 'long', color: '#5b2a6e' }, pot: { color: 'cream', shape: 'tall' } },
  salatalik: { form: 'stems', color: 'lime', leaf: 'heart', leafSize: 1.2, count: 2, height: 1.1, fruit: { shape: 'long', color: '#4f8a32' }, pot: { color: 'slate', shape: 'tall' } },
  marul: { form: 'rosette', dome: true, color: 'lime', leaf: 'round', count: 9, leafSize: 1.2, pot: { color: 'terracotta', shape: 'bowl' } },
  roka: { form: 'rosette', color: 'green', leaf: 'lance', count: 9, spread: 55, height: 1.05, pot: { color: 'cream', shape: 'bowl' } },
  kabak: { form: 'petioles', color: 'green', leaf: 'heart', count: 4, leafSize: 1.1, bloom: { shape: 'star', color: '#f5b731', center: ORANGE }, pot: { color: 'terracotta', shape: 'bowl' } },
  fasulye: { form: 'stems', color: 'green', leaf: 'heart', count: 2, height: 1.25, leafSize: 0.9, fruit: { shape: 'long', color: '#6fae45' }, pot: { color: 'sage', shape: 'tall' } },
  bezelye: { form: 'stems', color: 'lime', leaf: 'round', count: 3, height: 1.15, leafSize: 0.7, bloom: { shape: 'star', color: WHITE, size: 0.8 }, pot: { color: 'slate' } },
  havuc: { form: 'fern', color: 'lime', count: 5, height: 0.7, leafSize: 1.1, pot: { color: 'terracotta', shape: 'tall' } },
  // Sukulentler
  havortiya: { form: 'rosette', color: 'deep', leaf: 'fleshy', count: 9, spread: 30, height: 1.05, pattern: 'bands', pot: { color: 'cream' } },
  agav: { form: 'rosette', color: 'blue', leaf: 'fleshy', count: 9, spread: 70, height: 0.9, leafSize: 1.1, pot: { color: 'terracotta' } },
  'tas-bitkisi': { form: 'globe', color: 'silver', count: 3, bloom: { shape: 'daisy', color: YELLOW, center: WHITE }, bloomCount: 1, pot: { color: 'sand', shape: 'bowl' } },
  gasteria: { form: 'swords', color: 'deep', leaf: 'fleshy', pattern: 'spots', count: 4, height: 0.8, leafSize: 1.3, spread: 50, pot: { color: 'slate' } },
  'fil-calisi': { form: 'jade', color: 'lime', leafSize: 0.6, trunk: true, pot: { color: 'terracotta' } },
  damkorugu: { form: 'rosette', dome: true, color: 'red', leaf: 'fleshy', count: 10, leafSize: 0.8, pot: { color: 'terracotta', shape: 'bowl' } },
  // Kaktüsler
  mamillarya: { form: 'globe', color: 'green', count: 3, bloom: { shape: 'star', color: MAGENTA, size: 0.7 }, pot: { color: 'cream', shape: 'bowl' } },
  'tavsan-kulagi': { form: 'paddles', color: 'lime', count: 4, pot: { color: 'sand', shape: 'bowl' } },
  'altin-top': { form: 'globe', color: 'lime', count: 1, pot: { color: 'charcoal' } },
  'yilbasi-kaktusu': { form: 'trailing', color: 'deep', leaf: 'oval', leafSize: 1.1, bloom: { shape: 'bell', color: MAGENTA, center: PINK }, pot: { color: 'plum', shape: 'hanging' } },
  'sutun-kaktusu': { form: 'column', color: 'blue', count: 0, height: 1.15, leafSize: 0.85, pot: { color: 'charcoal', shape: 'tall' } },
  'piskopos-takkesi': { form: 'globe', color: 'deep', count: 1, pattern: 'spots', bloom: { shape: 'daisy', color: YELLOW }, pot: { color: 'sand' } },
  'ay-kaktusu': { form: 'globe', color: 'red', count: 1, pot: { color: 'cream' } },
  // Yapraklı salon bitkileri
  alokazya: { form: 'petioles', color: 'deep', leaf: 'heart', pattern: 'vein', count: 3, leafSize: 1.2, height: 1.1, pot: { color: 'charcoal' } },
  aglaonema: { form: 'petioles', color: 'green', leaf: 'lance', pattern: 'center', count: 5, spread: 55, pot: { color: 'cream' } },
  pilea: { form: 'petioles', color: 'green', leaf: 'round', count: 6, spread: 70, leafSize: 0.7, pot: { color: 'mustard' } },
  peperomya: { form: 'stalk', color: 'deep', leaf: 'round', stalks: 2, count: 4, leafSize: 0.9, height: 0.6, pot: { color: 'slate' } },
  kroton: { form: 'stalk', color: 'red', leaf: 'oval', pattern: 'vein', count: 6, leafSize: 1.1, pot: { color: 'charcoal' } },
  aspidistra: { form: 'swords', color: 'green', leaf: 'oval', count: 4, spread: 40, leafSize: 1.3, pot: { color: 'terracotta' } },
  fittonya: { form: 'rosette', dome: true, color: 'green', leaf: 'oval', pattern: 'vein', count: 9, leafSize: 1.1, pot: { color: 'cream', shape: 'bowl' } },
  maranta: { form: 'petioles', color: 'deep', leaf: 'oval', pattern: 'spots', count: 5, spread: 60, height: 0.7, pot: { color: 'sage' } },
  koleus: { form: 'stems', color: 'purple', leaf: 'heart', pattern: 'edge', count: 3, leafSize: 1.3, height: 0.8, pot: { color: 'mustard' } },
  kaladyum: { form: 'petioles', color: 'green', leaf: 'heart', pattern: 'pink', count: 4, leafSize: 1.1, pot: { color: 'cream' } },
  singonyum: { form: 'petioles', color: 'lime', leaf: 'heart', pattern: 'vein', count: 5, leafSize: 0.9, pot: { color: 'slate' } },
  // Sarkan bitkiler
  filodendron: { form: 'trailing', color: 'deep', leaf: 'heart', pot: { color: 'terracotta', shape: 'hanging' } },
  'telgraf-cicegi': { form: 'trailing', color: 'purple', leaf: 'lance', pattern: 'center', pot: { color: 'charcoal', shape: 'hanging' } },
  'mum-cicegi': { form: 'trailing', color: 'green', leaf: 'oval', leafSize: 1.1, bloom: { shape: 'pom', color: PINK, size: 0.8 }, pot: { color: 'cream', shape: 'hanging' } },
  sarmasik: { form: 'trailing', color: 'deep', leaf: 'heart', pattern: 'vein', pot: { color: 'slate', shape: 'hanging' } },
  'kalp-zinciri': { form: 'trailing', color: 'silver', leaf: 'heart', leafSize: 0.7, count: 3, pot: { color: 'plum', shape: 'hanging' } },
  'inci-dizisi': { form: 'trailing', color: 'green', pearls: true, pot: { color: 'terracotta', shape: 'hanging' } },
  'esek-kuyrugu': { form: 'trailing', color: 'blue', pearls: true, pot: { color: 'sand', shape: 'hanging' } },
  // Eğreltiler
  'kuskonmaz-egreltisi': { form: 'fern', color: 'lime', count: 6, height: 0.9, leafSize: 0.45, pot: { color: 'sage' } },
  'kus-yuvasi': { form: 'rosette', color: 'lime', leaf: 'oval', pattern: 'vein', count: 7, spread: 50, height: 1.05, pot: { color: 'slate' } },
  'venus-saci': { form: 'fern', color: 'green', count: 9, height: 0.8, leafSize: 0.7, pot: { color: 'cream', shape: 'bowl' } },
  'geyik-boynuzu': { form: 'straps', color: 'green', count: 6, spread: 50, leafSize: 2, height: 0.7, pot: { color: 'charcoal', shape: 'bowl' } },
  // Ağaçlar ve palmiyeler
  'ejder-agaci': { form: 'palm', color: 'deep', trunk: true, count: 3, height: 1.1, pot: { color: 'charcoal', shape: 'tall' } },
  yuka: { form: 'swords', color: 'green', leaf: 'lance', count: 7, spread: 70, height: 0.9, leafSize: 0.7, pot: { color: 'terracotta', shape: 'tall' } },
  'fil-ayagi': { form: 'straps', color: 'green', count: 11, spread: 50, height: 0.9, leafSize: 0.6, pot: { color: 'cream', shape: 'bowl' } },
  benjamin: { form: 'tree', color: 'green', leaf: 'oval', leafSize: 0.8, spread: 34, pot: { color: 'cream', shape: 'tall' } },
  'kentia-palmiyesi': { form: 'palm', color: 'deep', count: 4, pot: { color: 'terracotta', shape: 'tall' } },
  'salon-palmiyesi': { form: 'palm', color: 'green', count: 3, height: 0.8, pot: { color: 'slate' } },
  sikas: { form: 'fern', color: 'deep', count: 6, height: 0.85, leafSize: 0.7, pot: { color: 'charcoal', shape: 'bowl' } },
  nar: { form: 'tree', color: 'deep', leaf: 'lance', fruit: { shape: 'round', color: '#c2303a', size: 5 }, fruitCount: 3, pot: { color: 'terracotta' } },
  portakal: { form: 'tree', color: 'deep', leaf: 'oval', fruit: { shape: 'round', color: ORANGE, size: 5 }, fruitCount: 4, pot: { color: 'cream' } },
  incir: { form: 'tree', color: 'green', leaf: 'heart', leafSize: 1.2, fruit: { shape: 'round', color: '#6b3b6e', size: 4 }, fruitCount: 3, pot: { color: 'sand' } },
  defne: { form: 'tree', color: 'deep', leaf: 'lance', leafSize: 0.9, pot: { color: 'slate' } },
  pakira: { form: 'tree', color: 'lime', leaf: 'oval', leafSize: 1.1, spread: 36, pot: { color: 'terracotta', shape: 'tall' } },
  // Çiçekli bitkiler
  antoryum: { form: 'petioles', color: 'deep', leaf: 'heart', count: 4, bloom: { shape: 'spathe', color: '#d8333a', center: YELLOW }, pot: { color: 'charcoal' } },
  'cennet-kusu': { form: 'petioles', color: 'silver', leaf: 'oval', count: 4, height: 1.2, leafSize: 1.1, bloom: { shape: 'star', color: ORANGE, center: '#4a6fd1', size: 1.3 }, pot: { color: 'terracotta', shape: 'tall' } },
  kalanso: { form: 'stems', color: 'deep', leaf: 'round', count: 3, height: 0.8, leafSize: 1.2, bloom: { shape: 'pom', color: ORANGE, size: 0.9 }, pot: { color: 'cream' } },
  siklamen: { form: 'rosette', dome: true, color: 'deep', leaf: 'heart', pattern: 'vein', count: 8, bloomOnStalk: true, bloom: { shape: 'bract', color: MAGENTA, center: MAGENTA }, pot: { color: 'slate', shape: 'bowl' } },
  lale: { form: 'straps', color: 'green', count: 4, spread: 20, height: 0.75, leafSize: 2, bloom: { shape: 'cup', color: RED, size: 1.3 }, bloomCount: 1, pot: { color: 'terracotta' } },
  sumbul: { form: 'straps', color: 'deep', count: 5, spread: 18, height: 0.55, leafSize: 1.8, bloom: { shape: 'spike', color: BLUE, size: 1.3 }, bloomCount: 1, pot: { color: 'cream' } },
  nergis: { form: 'straps', color: 'lime', count: 6, spread: 22, height: 0.8, leafSize: 1.2, bloom: { shape: 'daisy', color: YELLOW, center: ORANGE }, bloomCount: 2, pot: { color: 'sage' } },
  amarilis: { form: 'straps', color: 'deep', count: 4, spread: 40, height: 0.8, leafSize: 2, bloom: { shape: 'star', color: RED, size: 1.6 }, bloomCount: 1, pot: { color: 'charcoal' } },
  gerbera: { form: 'rosette', color: 'green', leaf: 'oval', count: 7, spread: 60, height: 0.55, bloomOnStalk: true, bloom: { shape: 'daisy', color: CORAL, center: '#5a3a1a', size: 1.3 }, pot: { color: 'terracotta' } },
  kasimpati: { form: 'stems', color: 'deep', leaf: 'oval', count: 4, height: 0.7, leafSize: 0.9, bloom: { shape: 'daisy', color: YELLOW, center: ORANGE }, pot: { color: 'sand' } },
  petunya: { form: 'stems', color: 'green', leaf: 'oval', count: 3, height: 0.65, leafSize: 0.9, bloom: { shape: 'star', color: MAGENTA, size: 1.2 }, pot: { color: 'plum', shape: 'hanging' } },
  'kadife-cicegi': { form: 'stems', color: 'deep', leaf: 'lance', count: 3, height: 0.7, bloom: { shape: 'pom', color: ORANGE, size: 1.2 }, pot: { color: 'terracotta' } },
  begonvil: { form: 'stems', color: 'green', leaf: 'heart', count: 3, height: 1.1, leafSize: 0.8, bloom: { shape: 'bract', color: MAGENTA, center: WHITE }, pot: { color: 'sand', shape: 'tall' } },
  yasemin: { form: 'stems', color: 'deep', leaf: 'lance', count: 3, height: 1.2, leafSize: 0.6, bloom: { shape: 'star', color: WHITE, center: YELLOW }, pot: { color: 'cream', shape: 'tall' } },
  'kupe-cicegi': { form: 'trailing', color: 'deep', leaf: 'lance', bloom: { shape: 'bell', color: MAGENTA, center: PURPLE }, pot: { color: 'terracotta', shape: 'hanging' } },
  'hercai-menekse': { form: 'rosette', dome: true, color: 'lime', leaf: 'heart', count: 7, leafSize: 1.15, bloom: { shape: 'orchid', color: YELLOW, center: PURPLE }, pot: { color: 'plum' } },
  acelya: { form: 'stems', color: 'deep', leaf: 'oval', count: 4, height: 0.7, leafSize: 0.6, bloom: { shape: 'star', color: CORAL, size: 1.2 }, pot: { color: 'slate', shape: 'bowl' } },
  zambak: { form: 'straps', color: 'green', count: 6, spread: 30, height: 1.1, leafSize: 0.8, bloom: { shape: 'star', color: PINK, center: '#c0392b', size: 1.7 }, bloomCount: 2, pot: { color: 'terracotta', shape: 'tall' } },
  gala: { form: 'petioles', color: 'deep', leaf: 'heart', pattern: 'spots', count: 3, height: 0.9, bloom: { shape: 'spathe', color: YELLOW, center: ORANGE }, pot: { color: 'plum' } },
  bromelya: { form: 'rosette', color: 'deep', leaf: 'lance', count: 9, spread: 60, height: 1.05, bloom: { shape: 'bract', color: RED, center: YELLOW, size: 1.3 }, bloomCount: 1, pot: { color: 'cream' } },
  'cam-guzeli': { form: 'stems', color: 'lime', leaf: 'oval', count: 3, height: 0.75, leafSize: 0.9, bloom: { shape: 'daisy', color: '#e8608a', center: WHITE }, pot: { color: 'mustard', shape: 'bowl' } },
  'cin-gulu': { form: 'stems', color: 'deep', leaf: 'oval', count: 2, leafSize: 1.1, bloom: { shape: 'star', color: RED, center: YELLOW, size: 1.7 }, pot: { color: 'terracotta', shape: 'tall' } },
};

/** Tarifi olmayan türler için kategoriye göre başlangıç tarifi. */
export const categoryLooks: Record<PlantCategory | 'DEFAULT', PlantLook> = {
  HERB: { form: 'stems', color: 'green', leaf: 'oval' },
  VEGETABLE: { form: 'stems', color: 'green', leaf: 'oval', count: 2, fruit: { shape: 'round', color: RED } },
  SUCCULENT: { form: 'rosette', color: 'blue', leaf: 'fleshy', count: 7, spread: 55 },
  CACTUS: { form: 'column', color: 'green', count: 1 },
  FOLIAGE: { form: 'petioles', color: 'green', leaf: 'heart', count: 4 },
  FLOWERING: { form: 'stems', color: 'green', leaf: 'oval', bloom: { shape: 'daisy', color: PINK } },
  FERN: { form: 'fern', color: 'green' },
  HANGING: { form: 'trailing', color: 'green', leaf: 'heart', pot: { color: 'terracotta', shape: 'hanging' } },
  TREE: { form: 'tree', color: 'green', leaf: 'oval' },
  DEFAULT: { form: 'petioles', color: 'green', leaf: 'oval', count: 3 },
};

export const flowerColors = [PINK, YELLOW, LILAC, ORANGE, WHITE, RED, BLUE];
