import { BookOpen, Clock3 } from 'lucide-react';

/**
 * Render a small, safe subset of Markdown stored in articles.content.
 * Text is rendered as React text nodes: no raw HTML or dangerouslySetInnerHTML.
 * Supports headings, paragraphs, unordered / numbered lists, **bold** and *italic*.
 */
function inlineParts(value) {
  return String(value || '').split(/(\*\*[^*]+\*\*|\*[^*]+\*)/g).filter(Boolean).map((part, index) => {
    if (part.startsWith('**') && part.endsWith('**')) {
      return <strong key={index}>
        {part.slice(2, -2)}
      </strong>;
    }
    if (part.startsWith('*') && part.endsWith('*')) {
      return <em key={index}>
        {part.slice(1, -1)}
      </em>;
    }
    return part;
  });
}
function parseArticle(raw) {
  const lines = String(raw || '').replace(/\r\n/g, '\n').split('\n');
  const blocks = [];
  let i = 0;
  let counter = 0;
  while (i < lines.length) {
    const line = lines[i].trim();
    if (!line) {
      i++;
      continue;
    }
    const heading = /^(#{2,3})\s+(.+)$/.exec(line);
    if (heading) {
      blocks.push({
        type: 'heading',
        level: heading[1].length,
        title: heading[2],
        id: `article-part-${++counter}`
      });
      i++;
      continue;
    }
    const unordered = /^[-*]\s+/.test(line);
    const ordered = /^\d+\.\s+/.test(line);
    if (unordered || ordered) {
      const items = [];
      while (i < lines.length) {
        const row = lines[i].trim();
        if (!(ordered ? /^\d+\.\s+/.test(row) : /^[-*]\s+/.test(row))) break;
        items.push(row.replace(ordered ? /^\d+\.\s+/ : /^[-*]\s+/, ''));
        i++;
      }
      blocks.push({
        type: ordered ? 'ol' : 'ul',
        items
      });
      continue;
    }
    const paragraphs = [line];
    i++;
    while (i < lines.length && lines[i].trim() && !/^(#{2,3}\s+|[-*]\s+|\d+\.\s+)/.test(lines[i].trim())) {
      paragraphs.push(lines[i].trim());
      i++;
    }
    blocks.push({
      type: 'paragraph',
      value: paragraphs.join(' ')
    });
  }
  return blocks;
}
export function ArticleContent({
  content
}) {
  const blocks = parseArticle(content);
  const headings = blocks.filter(block => block.type === 'heading' && block.level === 2);
  const wordCount = String(content || '').trim().split(/\s+/).filter(Boolean).length;
  const readMinutes = Math.max(1, Math.ceil(wordCount / 180));
  return <>
    <div className="ms-blog-reading-time"><Clock3 size={16} /> Khoảng {readMinutes} phút đọc</div>
    {headings.length > 2 && <nav className="ms-blog-toc" aria-label="Mục lục bài viết">
      <div className="ms-blog-toc-title"><BookOpen size={19} /> Nội dung bài viết</div>
      <ol>
        {headings.map((heading, index) => <li key={heading.id}>
          <a href={`#${heading.id}`}>
            <span>
              {String(index + 1).padStart(2, '0')}
            </span>
            {heading.title}
          </a>
        </li>)}
      </ol>
    </nav>}
    <div className="ms-blog-body">
      {blocks.map((block, index) => {
        if (block.type === 'heading') {
          const Heading = block.level === 2 ? 'h2' : 'h3';
          return <Heading key={index} id={block.id}>
            {inlineParts(block.title)}
          </Heading>;
        }
        if (block.type === 'ul' || block.type === 'ol') {
          const List = block.type;
          return <List key={index}>
            {block.items.map((item, k) => <li key={k}>
              {inlineParts(item)}
            </li>)}
          </List>;
        }
        return <p key={index} className={block.value.startsWith('Nguồn tham khảo:') ? 'ms-blog-sources' : ''}>
          {inlineParts(block.value)}
        </p>;
      })}
    </div>
  </>;
}
