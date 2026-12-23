/**
 * Bir bitki çiziminin tarifi. Tarifler sunum bilgisidir (bakım verisi değildir), bu yüzden veritabanında değil
 * arayüzde, tür kısa adına (slug) göre tutulur. Tarifi olmayan türler (ör. yöneticinin sonradan eklediği) için
 * kategoriye göre bir tarif seçilir ve kısa ada göre renk/saksı değiştirilerek yine farklı görünmesi sağlanır.
 */
export type LeafShape = 'oval' | 'lance' | 'heart' | 'round' | 'fleshy' | 'split' | 'needle';
export type LeafPattern = 'vein' | 'edge' | 'center' | 'stripes' | 'bands' | 'spots' | 'pink';

export interface Bloom {
  shape: 'daisy' | 'star' | 'cup' | 'bell' | 'pom' | 'spike' | 'rose' | 'spathe' | 'bract' | 'orchid';
  color: string;
  center?: string;
  size?: number;
}

export interface Fruit {
  shape: 'round' | 'long' | 'berry' | 'heart';
  color: string;
  size?: number;
}

export interface PotStyle {
  color: 'terracotta' | 'sand' | 'cream' | 'slate' | 'plum' | 'charcoal' | 'sage' | 'mustard';
  shape?: 'classic' | 'bowl' | 'tall' | 'hanging';
}

export interface PlantLook {
  form: 'stems' | 'rosette' | 'straps' | 'swords' | 'stalk' | 'petioles' | 'trailing' | 'fern' | 'palm' | 'tree'
    | 'column' | 'globe' | 'paddles' | 'jade' | 'orchid';
  color: 'green' | 'deep' | 'lime' | 'silver' | 'blue' | 'purple' | 'red' | 'gold';
  leaf?: LeafShape;
  pattern?: LeafPattern;
  /** Yaprak, dal veya sap sayısı (biçime göre). */
  count?: number;
  /** Birden fazla gövde (stalk biçimi). */
  stalks?: number;
  /** 1 = normal boy. */
  height?: number;
  leafSize?: number;
  /** Yelpaze açısı veya taç genişliği (biçime göre). */
  spread?: number;
  /** Gövde ağaç kabuğu renginde. */
  trunk?: boolean;
  /** İnci dizisi gibi boncuk yapraklar (trailing biçimi). */
  pearls?: boolean;
  bloom?: Bloom;
  bloomCount?: number;
  /** Rozet biçiminde: alçak, geniş kubbe şeklinde (ekeverya, menekşe gibi). */
  dome?: boolean;
  /** Rozet biçiminde çiçekler yaprakların arasında değil, uzun saplar üzerinde. */
  bloomOnStalk?: boolean;
  fruit?: Fruit;
  fruitCount?: number;
  pot?: PotStyle;
}
