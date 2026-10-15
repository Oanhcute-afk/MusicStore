import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { api } from '../api';
import { ChevronDown, ChevronRight, X } from 'lucide-react';

// All links search the ACTUAL MusicStore catalog. A subtype/brand absent from
// the 20-product seed produces an honest empty result, never invented products.
const item = (label, filters = {}) => ({
  label,
  filters
});
const cat = (categoryId, q = null, extra = {}) => ({
  categoryId,
  ...(q ? {
    q
  } : {}),
  ...extra
});
const brand = (categoryId, brandName, q = null) => ({
  ...cat(categoryId, q),
  brandName
});
const MENU = [
  {
    id: 'piano',
    label: 'ĐÀN PIANO',
    categoryIds: [2],
    groups: [
      {
        title: 'Dòng đàn piano',
        links: [
          item('Piano điện', cat(2, 'Piano Điện')),
          item('Piano cơ', cat(2, 'Piano Cơ')),
          item('Grand Piano', cat(2, 'Grand Piano'))
        ]
      },
      {
        title: 'Piano điện theo hãng',
        links: ['Yamaha', 'Roland', 'Casio', 'Kawai', 'Korg', 'Nux'].map(name => item(`Piano ${name}`, brand(2, name, 'Piano Điện')))
      },
      {
        title: 'Piano theo mức giá',
        links: [
          item('Dưới 10 triệu', cat(2, null, {
            maxPrice: 9999999
          })),
          item('10 – dưới 20 triệu', cat(2, null, {
            minPrice: 10000000,
            maxPrice: 19999999
          })),
          item('20 – dưới 50 triệu', cat(2, null, {
            minPrice: 20000000,
            maxPrice: 49999999
          })),
          item('50 – dưới 100 triệu', cat(2, null, {
            minPrice: 50000000,
            maxPrice: 99999999
          })),
          item('Từ 100 triệu', cat(2, null, {
            minPrice: 100000000
          }))
        ]
      },
      {
        title: 'Thương hiệu',
        links: ['Yamaha', 'Roland', 'Casio', 'Kawai', 'Korg', 'Steinway'].map(name => item(name, brand(2, name)))
      }
    ]
  },
  {
    id: 'guitar',
    label: 'ĐÀN GUITAR',
    categoryIds: [1],
    tabbed: true,
    groups: [
      {
        title: 'Đàn Guitar Acoustic',
        links: [
          item('Tất cả guitar acoustic', cat(1, 'Acoustic')),
          ...['Yamaha', 'Fender', 'Ibanez', 'Taylor', 'Martin'].map(name => item(`Guitar Acoustic ${name}`, brand(1, name, name === 'Fender' ? null : 'Acoustic')))
        ]
      },
      {
        title: 'Đàn Guitar Classic',
        links: [
          item('Tất cả guitar classic', cat(1, 'Classic')),
          ...['Cordoba', 'Yamaha', 'Ibanez', 'Fender'].map(name => item(`Guitar Classic ${name}`, brand(1, name, 'Classic')))
        ]
      },
      {
        title: 'Đàn Guitar Điện',
        links: [
          item('Tất cả guitar điện', cat(1, 'Guitar Điện')),
          ...['Ibanez', 'Fender', 'Yamaha'].map(name => item(`Guitar Điện ${name}`, brand(1, name, 'Guitar Điện')))
        ]
      },
      {
        title: 'Guitar Bass',
        links: [
          item('Guitar Bass', cat(1, 'Bass')),
          item('Bass Fender', brand(1, 'Fender', 'Bass')),
          item('Bass Ibanez', brand(1, 'Ibanez', 'Bass'))
        ]
      },
      {
        title: 'Smart Guitar',
        links: [item('Smart Guitar', cat(1, 'Smart'))]
      },
      {
        title: 'Thương hiệu & ngân sách',
        links: [
          item('Yamaha', brand(1, 'Yamaha')),
          item('Fender', brand(1, 'Fender')),
          item('Ibanez', brand(1, 'Ibanez')),
          item('Cordoba', brand(1, 'Cordoba')),
          item('Guitar dưới 5 triệu', cat(1, null, {
            maxPrice: 4999999
          })),
          item('Guitar từ 5–10 triệu', cat(1, null, {
            minPrice: 5000000,
            maxPrice: 9999999
          }))
        ]
      }
    ]
  },
  {
    id: 'drum',
    label: 'TRỐNG & BỘ GÕ',
    categoryIds: [4],
    groups: [
      {
        title: 'Trống cơ',
        links: [
          item('Bộ trống cơ', cat(4, 'Bộ Trống')),
          item('Trống Pearl', brand(4, 'Pearl')),
          item('Trống Yamaha', brand(4, 'Yamaha')),
          item('Trống Tama', cat(4, 'Tama'))
        ]
      },
      {
        title: 'Trống điện',
        links: [
          item('Bộ trống điện', cat(4, 'Trống Điện')),
          item('Trống Roland', brand(4, 'Roland', 'Trống Điện')),
          item('Trống Yamaha', brand(4, 'Yamaha', 'Trống Điện'))
        ]
      },
      {
        title: 'Các dòng khác',
        links: [
          item('Trống Snare', cat(4, 'Snare')),
          item('Trống Cajon', cat(4, 'Cajon')),
          item('Phụ kiện trống', cat(9, 'Trống'))
        ]
      }
    ]
  },
  {
    id: 'amp',
    label: 'AMPLIFIER',
    categoryIds: [10],
    tabbed: true,
    groups: [
      {
        title: 'Loại Amplifier',
        links: [
          item('Ampli guitar', cat(10, 'Ampli Guitar')),
          item('Ampli bass', cat(10, 'Ampli Bass')),
          item('Ampli acoustic', cat(10, 'Ampli Acoustic')),
          item('Ampli keyboard', cat(10, 'Ampli Keyboard'))
        ]
      },
      {
        title: 'Thương hiệu',
        links: ['Yamaha', 'Fender', 'Roland', 'Marshall', 'Boss'].map(name => item(`Ampli ${name}`, brand(10, name, 'Ampli')))
      },
      {
        title: 'Theo ngân sách',
        links: [
          item('Dưới 5 triệu', cat(10, 'Ampli', {
            maxPrice: 4999999
          })),
          item('5 – dưới 10 triệu', cat(10, 'Ampli', {
            minPrice: 5000000,
            maxPrice: 9999999
          })),
          item('Từ 10 triệu', cat(10, 'Ampli', {
            minPrice: 10000000
          }))
        ]
      }
    ]
  },
  {
    id: 'organ',
    label: 'ĐÀN ORGAN',
    categoryIds: [3],
    groups: [
      {
        title: 'Keyboard & Organ',
        links: [
          item('Tất cả Keyboard & Organ', cat(3)),
          item('Keyboard', cat(3, 'Keyboard')),
          item('Đàn Organ', cat(3, 'Organ')),
          item('Keyboard di động', cat(3, 'Keyboard'))
        ]
      },
      {
        title: 'Thương hiệu Organ',
        links: ['Yamaha', 'Casio', 'Roland', 'Korg'].map(name => item(name, brand(3, name)))
      },
      {
        title: 'Thiết bị làm nhạc',
        links: [
          item('Synthesizer', cat(3, 'Synthesizer')),
          item('Workstation', cat(3, 'Workstation')),
          item('MIDI Controller', cat(10, 'MIDI'))
        ]
      }
    ]
  },
  {
    id: 'strings',
    label: 'UKULELE & VIOLIN',
    categoryIds: [5, 6],
    groups: [
      {
        title: 'Kích cỡ Ukulele',
        links: [
          item('Soprano (KA-15S)', cat(6, 'KA-15S')),
          item('Concert (KA-C)', cat(6, 'KA-C')),
          item('Tenor', cat(6, 'Tenor')),
          item('Baritone', cat(6, 'Baritone'))
        ]
      },
      {
        title: 'Đàn Ukulele',
        links: [
          item('Tất cả ukulele', cat(6)),
          item('Ukulele Kala', brand(6, 'Kala')),
          item('Ukulele Yamaha', brand(6, 'Yamaha'))
        ]
      },
      {
        title: 'Đàn Violin',
        links: [
          item('Tất cả violin', cat(5)),
          item('Violin Yamaha', brand(5, 'Yamaha')),
          item('Violin Suzuki', brand(5, 'Suzuki')),
          item('Violin 4/4', cat(5, '4/4'))
        ]
      },
      {
        title: 'Các loại dây khác',
        links: [item('Cello', cat(5, 'Cello')), item('Violin điện', cat(5, 'Điện'))]
      }
    ]
  },
  {
    id: 'wind',
    label: 'KÈN & SÁO',
    categoryIds: [7],
    groups: [
      {
        title: 'Kèn Saxophone',
        links: [
          item('Saxophone Alto', cat(7, 'Saxophone Alto')),
          item('Saxophone Tenor', cat(7, 'Saxophone Tenor'))
        ]
      },
      {
        title: 'Sáo',
        links: [
          item('Sáo Recorder', cat(7, 'Sáo Recorder')),
          item('Sáo Flute', cat(7, 'Flute')),
          item('Sáo Yamaha', brand(7, 'Yamaha', 'Sáo'))
        ]
      },
      {
        title: 'Kèn Harmonica',
        links: [
          item('Harmonica', cat(7, 'Harmonica')),
          item('Suzuki Folkmaster', brand(7, 'Suzuki', 'Harmonica'))
        ]
      },
      {
        title: 'Kèn đồng',
        links: [item('Trumpet', cat(7, 'Trumpet')), item('Trombone', cat(7, 'Trombone'))]
      }
    ]
  },
  {
    id: 'audio',
    label: 'ÂM THANH',
    categoryIds: [9, 10],
    groups: [
      {
        title: 'Amplifier',
        links: [item('Ampli Guitar', cat(10, 'Ampli Guitar')), item('Ampli Yamaha', brand(10, 'Yamaha', 'Ampli'))]
      },
      {
        title: 'Loa & Tai nghe',
        links: [item('Loa', cat(10, 'Loa')), item('Tai nghe', cat(10, 'Tai nghe'))]
      },
      {
        title: 'Microphone & Mixer',
        links: [item('Microphone', cat(10, 'Micro')), item('Mixer', cat(10, 'Mixer'))]
      },
      {
        title: 'Phụ kiện / Recording',
        links: [item('Dây guitar', cat(9, 'Dây Guitar')), item('Audio interface', cat(10, 'Audio Interface'))]
      }
    ]
  },
  {
    id: 'knowledge',
    label: 'KINH NGHIỆM',
    to: '/articles',
    groups: [
      {
        title: 'Hướng dẫn chọn mua',
        links: [
          item('Cách chọn đàn cho người mới', {
            to: '/articles'
          }),
          item('Chọn Guitar Acoustic', {
            to: '/articles'
          }),
          item('So sánh Piano & Keyboard', {
            to: '/articles'
          })
        ]
      },
      {
        title: 'Học & bảo quản nhạc cụ',
        links: [
          item('Học đàn guitar', {
            to: '/articles'
          }),
          item('Bảo quản đàn', {
            to: '/articles'
          }),
          item('Tìm hiểu nhạc cụ Việt Nam', {
            to: '/articles'
          })
        ]
      }
    ]
  }
];
function buildLink(filters, brands) {
  if (filters.to) return filters.to;
  const p = new URLSearchParams();
  if (filters.categoryId) p.set('categoryId', String(filters.categoryId));
  if (filters.q) p.set('q', filters.q);
  if (filters.brandName) {
    const real = brands.find(b => b.name.toLocaleLowerCase('vi-VN') === filters.brandName.toLocaleLowerCase('vi-VN'));
    if (real) p.set('brandId', String(real.id)); else p.set('q', [filters.q, filters.brandName].filter(Boolean).join(' '));
  }
  if (filters.minPrice != null) p.set('minPrice', String(filters.minPrice));
  if (filters.maxPrice != null) p.set('maxPrice', String(filters.maxPrice));
  return '/products' + (p.size ? `?${p.toString()}` : '');
}

// Hover intent: ignore a quick pass over the navigation bar.
const OPEN_DELAY = 280;
const SWITCH_DELAY = 180;
const CLOSE_DELAY = 160;
const GROUP_DELAY = 65;
// V5: menu motion is always enabled; no per-browser preference.
export default function MegaCatalogNav() {
  // Keep the last section mounted for the exit animation; inert disables its links.
  const [active, setActive] = useState(null);
  const [visible, setVisible] = useState(false);
  const [groupIndex, setGroupIndex] = useState(0);
  const [brands, setBrands] = useState([]);
  const location = useLocation();
  const section = MENU.find(m => m.id === active);
  const rootRef = useRef(null);
  const panelRef = useRef(null);
  const menuTimer = useRef(null);
  const groupTimer = useRef(null);
  const hoverDismiss = useRef(false);
  const cancelMenu = useCallback(() => {
    window.clearTimeout(menuTimer.current);
    menuTimer.current = null;
  }, []);
  const cancelGroup = useCallback(() => {
    window.clearTimeout(groupTimer.current);
    groupTimer.current = null;
  }, []);
  const close = useCallback(() => {
    cancelMenu();
    cancelGroup();
    setVisible(false);
  }, [cancelMenu, cancelGroup]);
  useEffect(() => {
    api.get('/catalog/brands').then(r => setBrands(Array.isArray(r.data) ? r.data : [])).catch(() => { });
  }, []);
  // Close even when only the search parameters change on /products.
  useEffect(() => {
    close();
  }, [location.key, location.pathname, location.search, close]);
  useEffect(() => () => {
    cancelMenu();
    cancelGroup();
  }, [cancelMenu, cancelGroup]);
  useEffect(() => {
    const onKey = event => {
      if (event.key !== 'Escape') return;
      // Restore focus only for keyboard users inside the panel.
      if (panelRef.current?.contains(document.activeElement)) {
        rootRef.current?.querySelector(`[data-menu-id="${active}"]`)?.focus();
      }
      close();
    };
    const onOutside = event => {
      if (!rootRef.current?.contains(event.target)) close();
    };
    window.addEventListener('keydown', onKey);
    document.addEventListener('pointerdown', onOutside);
    return () => {
      window.removeEventListener('keydown', onKey);
      document.removeEventListener('pointerdown', onOutside);
    };
  }, [active, close]);
  useEffect(() => {
    if (!visible) return;
    const syncOverlay = () => {
      const root = rootRef.current;
      if (root) root.style.setProperty('--ms-mega-top', `${root.getBoundingClientRect().bottom}px`);
    };
    syncOverlay();
    window.addEventListener('resize', syncOverlay);
    window.addEventListener('scroll', syncOverlay, {
      passive: true
    });
    const observer = typeof ResizeObserver !== 'undefined' ? new ResizeObserver(syncOverlay) : null;
    if (rootRef.current) observer?.observe(rootRef.current);
    if (rootRef.current?.parentElement) observer?.observe(rootRef.current.parentElement);
    return () => {
      window.removeEventListener('resize', syncOverlay);
      window.removeEventListener('scroll', syncOverlay);
      observer?.disconnect();
    };
  }, [visible]);
  function showMenu(id, mouseInteraction = true) {
    hoverDismiss.current = mouseInteraction;
    cancelMenu();
    cancelGroup();
    const root = rootRef.current;
    if (root) root.style.setProperty('--ms-mega-top', `${root.getBoundingClientRect().bottom}px`);
    if (!visible || active !== id) setGroupIndex(0);
    setActive(id);
    setVisible(true);
  }
  function scheduleOpen(id) {
    hoverDismiss.current = true;
    cancelMenu();
    cancelGroup();
    if (visible && active === id) return;
    menuTimer.current = window.setTimeout(() => showMenu(id), visible ? SWITCH_DELAY : OPEN_DELAY);
  }
  function scheduleClose() {
    cancelMenu();
    cancelGroup();
    if (visible && hoverDismiss.current) menuTimer.current = window.setTimeout(close, CLOSE_DELAY);
  }
  function selectGroup(i) {
    cancelGroup();
    setGroupIndex(i);
  }
  function scheduleGroup(i) {
    cancelGroup();
    if (groupIndex !== i) groupTimer.current = window.setTimeout(() => selectGroup(i), GROUP_DELAY);
  }
  const panelId = 'ms-mega-catalog';
  return <div
    ref={rootRef}
    className="ms-category-nav-root"
    data-mega-version="5"
    data-menu-motion="on"
    onPointerLeave={event => {
      if (event.pointerType === 'mouse') scheduleClose();
    }}
    onBlur={event => {
      if (!event.currentTarget.contains(event.relatedTarget)) close();
    }}
  >
    <nav className="ms-category-nav container" aria-label="Danh mục nhạc cụ nhanh">
      {MENU.map(menu => <button
        key={menu.id}
        type="button"
        data-menu-id={menu.id}
        className={'ms-category-tab' + (visible && active === menu.id ? ' selected' : '')}
        aria-expanded={visible && active === menu.id}
        aria-controls={panelId}
        onPointerEnter={event => {
          if (event.pointerType === 'mouse') scheduleOpen(menu.id);
        }}
        onPointerLeave={event => {
          if (event.pointerType === 'mouse') cancelMenu();
        }}
        onClick={event => visible && active === menu.id ? close() : showMenu(menu.id, event.detail > 0 && (!event.nativeEvent.pointerType || event.nativeEvent.pointerType === 'mouse'))}
      >
        {menu.label}
        <ChevronDown size={12} />
      </button>)}
    </nav>
    <div
      className={'ms-mega-overlay' + (visible ? ' is-open' : '')}
      onClick={close}
      onPointerEnter={e => {
        if (e.pointerType === 'mouse') scheduleClose();
      }}
      aria-hidden="true"
    />
    <div
      ref={panelRef}
      id={panelId}
      className={'ms-mega-catalog' + (visible ? ' is-open' : '')}
      role="region"
      aria-label={section ? `Lọc nhanh ${section.label}` : 'Lọc nhanh nhạc cụ'}
      inert={!visible}
      aria-hidden={!visible}
      onPointerEnter={e => {
        if (e.pointerType === 'mouse') cancelMenu();
      }}
    >
      {section && <div className="container ms-mega-inner ms-mega-section-enter" key={section.id}>
        <div className="ms-mega-mobile-head">
          <strong>
            {section.label}
          </strong>
          <button type="button" onClick={close} aria-label="Đóng danh mục">
            <X size={20} />
          </button>
        </div>
        {section.tabbed ? <div className="ms-mega-tabbed">
          <div className="ms-mega-side" role="group" aria-label="Nhóm sản phẩm">
            {section.groups.map((group, i) => <button
              key={group.title}
              type="button"
              className={'ms-mega-side-button' + (groupIndex === i ? ' active' : '')}
              aria-pressed={groupIndex === i}
              aria-controls={`${panelId}-${section.id}-group-${i}`}
              onPointerEnter={e => {
                if (e.pointerType === 'mouse') scheduleGroup(i);
              }}
              onPointerLeave={e => {
                if (e.pointerType === 'mouse') cancelGroup();
              }}
              onFocus={() => selectGroup(i)}
              onClick={() => selectGroup(i)}
            >
              <span className="ms-mega-side-label">
                {group.title}
              </span>
              <ChevronRight size={15} aria-hidden="true" />
            </button>)}
          </div>
          {/* Keep group panels mounted in the same grid cell. Fade the previous
                group out and the next one in without resizing the menu or remounting links. */}
          <div className="ms-mega-tab-content">
            {section.groups.map((group, i) => <div
              key={group.title}
              id={`${panelId}-${section.id}-group-${i}`}
              className={'ms-mega-group-panel' + (groupIndex === i ? ' is-current' : '')}
              aria-hidden={groupIndex !== i}
              inert={groupIndex !== i}
            >
              <strong className="ms-mega-title">
                {group.title}
              </strong>
              <div className="ms-mega-link-grid">
                {group.links.map(entry => <Link
                  className="ms-mega-link"
                  key={entry.label}
                  to={buildLink(entry.filters, brands)}
                  onClick={close}
                >
                  <span className="ms-mega-link-label">
                    {entry.label}
                  </span>
                </Link>)}
              </div>
            </div>)}
          </div>
        </div> : <div className={'ms-mega-groups columns-' + Math.min(section.groups.length, 5)}>
          {section.groups.map(group => <div className="ms-mega-group" key={group.title}>
            <h3>
              {group.title}
            </h3>
            {group.links.map(entry => <Link
              className="ms-mega-link"
              key={entry.label}
              to={buildLink(entry.filters, brands)}
              onClick={close}
            >
              <span className="ms-mega-link-label">
                {entry.label}
              </span>
            </Link>)}
          </div>)}
        </div>}
        <div className="ms-mega-footer">
          <Link to={section.to || `/products?categoryId=${section.categoryIds?.[0] || ''}`} onClick={close}>
            <span>Xem tất cả {section.label.toLocaleLowerCase('vi-VN')}</span>
            <ChevronRight size={14} />
          </Link>
        </div>
      </div>}
    </div>
  </div>;
}
