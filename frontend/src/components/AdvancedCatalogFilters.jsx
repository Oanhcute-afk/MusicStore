import { useState } from 'react';
import { SlidersHorizontal, X, ChevronDown } from 'lucide-react';
import { selectedAttributes, toggleValue, toggleAttribute, clearAdvanced } from './catalogFilterState.mjs';
import './catalog-multifilter.css';
const typeLabels = {
  'piano dien': 'Piano điện',
  'piano co': 'Piano cơ',
  'grand piano': 'Grand Piano',
  'guitar acoustic': 'Guitar Acoustic',
  'guitar classic': 'Guitar Classic',
  'guitar dien': 'Guitar điện',
  'guitar bass': 'Guitar Bass',
  'smart guitar': 'Smart Guitar',
  'keyboard': 'Keyboard / Organ',
  'trong dien': 'Trống điện',
  'trong co': 'Trống cơ',
  'cajon': 'Cajon',
  'snare': 'Trống snare',
  'bo go': 'Bộ gõ',
  'drum pad': 'Pad trống',
  'violin': 'Violin',
  'violin dien': 'Violin điện',
  'cello': 'Cello',
  'ukulele': 'Ukulele',
  'saxophone': 'Saxophone',
  'harmonica': 'Harmonica',
  'trumpet': 'Trumpet',
  'trombone': 'Trombone',
  'flute': 'Flute',
  'recorder': 'Recorder',
  'sao': 'Sáo',
  'dan toc': 'Nhạc cụ dân tộc',
  'day guitar': 'Dây Guitar',
  'phu kien': 'Phụ kiện',
  'ampli guitar': 'Ampli Guitar',
  'ampli bass': 'Ampli Bass',
  'ampli acoustic': 'Ampli Acoustic',
  'ampli keyboard': 'Ampli Keyboard',
  'microphone': 'Microphone',
  'tai nghe': 'Tai nghe',
  'audio interface': 'Audio Interface',
  'loa kiem am': 'Loa kiểm âm',
  'mixer': 'Mixer',
  'midi controller': 'MIDI Controller',
  'synthesizer': 'Synthesizer'
};
const displayType = v => typeLabels[v] || v;
export default function AdvancedCatalogFilters({
  query,
  setQuery,
  facets,
  brands,
  categoryName,
  loading,
  error
}) {
  // Public.jsx mounts this component with key={categoryKey}. Each category starts collapsed.
  const [open, setOpen] = useState(false);
  const selected = selectedAttributes(query),
    selectedBrands = query.getAll('brandId'),
    types = query.getAll('instrumentType');
  const brandName = id => brands.find(b => String(b.id) === String(id))?.name || `Thương hiệu #${id}`;
  const attributeRows = facets?.attributes || [];
  const attributeGroups = new Map();
  for (const x of attributeRows) {
    const id = String(x.attributeId);
    if (!attributeGroups.has(id)) attributeGroups.set(id, {
      name: x.name,
      options: []
    });
    attributeGroups.get(id).options.push(x);
  }
  // Preserve checked choices while loading or after a catalog change.
  for (const [id, value] of selected) {
    if (!attributeGroups.has(id)) attributeGroups.set(id, {
      name: `Thuộc tính #${id}`,
      options: []
    });
    const g = attributeGroups.get(id);
    if (!g.options.some(x => x.value === value)) g.options.push({
      value
    });
  }
  const brandOptions = (facets?.brands || []).map(x => ({
    ...x,
    value: String(x.value)
  }));
  for (const id of selectedBrands) if (!brandOptions.some(x => x.value === id)) brandOptions.push({
    value: id
  });
  const typeOptions = [...(facets?.instrument_type || [])];
  for (const value of types) if (!typeOptions.some(x => x.value === value)) typeOptions.push({
    value
  });
  const chips = [
    ...types.map(v => ({
      key: 'type:' + v,
      label: displayType(v),
      remove: () => setQuery(toggleValue(query, 'instrumentType', v))
    })),
    ...selectedBrands.map(v => ({
      key: 'brand:' + v,
      label: brandName(v),
      remove: () => setQuery(toggleValue(query, 'brandId', v))
    })),
    ...selected.map(([id, v]) => ({
      key: `attr:${id}:${v}`,
      label: v,
      title: attributeGroups.get(id)?.name,
      remove: () => setQuery(toggleAttribute(query, id, v))
    }))
  ];
  // A compact dropdown per facet; checkboxes stay inside it so multi-selection is preserved.
  const group = (id, name, options, isChecked, toggle, format = v => v) => {
    const chosen = options.filter(x => isChecked(String(x.value)));
    const chosenText = chosen.map(x => format(String(x.value))).join(', ');
    const clearGroup = () => {
      let next = query;
      for (const x of chosen) next = toggle(next, String(x.value));
      setQuery(next);
    };
    return <div className="ms-multi-group" key={id}>
      <div className="ms-multi-group-label" id={`catalog-facet-${id}`}>
        {name}
      </div>
      <details className="ms-multi-dropdown" name="musicstore-catalog-facet">
        <summary
          className="ms-multi-dropdown-trigger"
          aria-labelledby={`catalog-facet-${id} catalog-facet-value-${id}`}
          title={chosenText || 'Tất cả'}
        >
          <span className="ms-multi-dropdown-value" id={`catalog-facet-value-${id}`}>
            {chosenText || 'Tất cả'}
          </span>
          <ChevronDown size={16} aria-hidden="true" />
        </summary>
        <div className="ms-multi-dropdown-options" role="group" aria-labelledby={`catalog-facet-${id}`}>
          <button
            type="button"
            className="ms-multi-all"
            disabled={!chosen.length}
            onClick={clearGroup}
          >Tất cả (bỏ chọn nhóm này)</button>
          {options.map(x => <label className="ms-multi-option" key={x.value}>
            <input
              type="checkbox"
              checked={isChecked(String(x.value))}
              onChange={() => setQuery(toggle(query, String(x.value)))}
            />
            <span>
              {format(String(x.value))}
            </span>
          </label>)}
        </div>
      </details>
    </div>;
  };
  return <section className="ms-multi-filter" aria-label="Bộ lọc nâng cao">
    <div className="ms-multi-header">
      <button
        type="button"
        className="ms-multi-toggle"
        aria-expanded={open}
        aria-controls="catalog-advanced-content"
        onClick={() => setOpen(v => !v)}
      >
        <SlidersHorizontal size={18} />
        <strong>Bộ lọc nâng cao – {categoryName || 'Danh mục'}</strong>
        <ChevronDown size={17} className={open ? 'is-open' : ''} />
      </button>
      <button
        type="button"
        className="ms-multi-clear"
        disabled={!chips.length}
        onClick={() => setQuery(clearAdvanced(query))}
      >Xóa bộ lọc nâng cao</button>
    </div>
    {chips.length > 0 && <div className="ms-multi-chips">
      {chips.map(c => <button
        type="button"
        key={c.key}
        title={c.title ? `${c.title}: ${c.label}` : c.label}
        aria-label={'Bỏ lọc ' + (c.title ? c.title + ': ' : '') + c.label}
        onClick={c.remove}
      >
        {c.label}
        <X size={13} />
      </button>)}
    </div>}
    <div id="catalog-advanced-content" hidden={!open}>
      {open && <>
        <div className="ms-multi-grid" aria-busy={loading}>
          {typeOptions.length > 0 && group('type', 'Dòng nhạc cụ', typeOptions, v => types.includes(v), (q, v) => toggleValue(q, 'instrumentType', v), displayType)}
          {brandOptions.length > 0 && group('brand', 'Thương hiệu', brandOptions, v => selectedBrands.includes(v), (q, v) => toggleValue(q, 'brandId', v), brandName)}
          {[...attributeGroups].map(([id, g]) => group('attr-' + id, g.name, g.options, v => selected.some(([k, val]) => k === id && val === v), (q, v) => toggleAttribute(q, id, v)))}
          {!loading && !error && !typeOptions.length && !brandOptions.length && !attributeGroups.size && <p className="muted">Danh mục chưa có thuộc tính lọc.</p>}
        </div>
        <p className="ms-multi-help">Có thể chọn nhiều giá trị trong cùng nhóm hoặc kết hợp các nhóm thông số khác nhau.</p>
      </>}
    </div>
  </section>;
}
