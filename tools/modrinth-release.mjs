// Uploads a Lyricraft release to Modrinth.
// The token is read from modrinth-token.txt in the project folder (that file is in .gitignore).
//
//   node tools/modrinth-release.mjs body                                   saves the current page text to build/modrinth-body-old.md
//   node tools/modrinth-release.mjs release <jar> <notes.md> <page.md> <galleryDir>
//   node tools/modrinth-release.mjs gallery-remove "Title one|Title two"
//
// Gallery images are named NN_[featured_]Title-with-dashes.png.
import fs from 'node:fs';
import path from 'node:path';

const [, , cmd, ...rest] = process.argv;
const root = path.resolve(path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1')), '..');
const token = fs.readFileSync(path.join(root, 'modrinth-token.txt'), 'utf8')
	.split(/\r?\n/).map(l => l.trim()).find(l => l && !l.startsWith('#'));
if (!token) throw new Error('put your Modrinth token in modrinth-token.txt first');
const API = 'https://api.modrinth.com';
const UA = 'karfakias/lyricraft (release script)'; // Modrinth asks for a unique User-Agent
const H = {Authorization: token, 'User-Agent': UA};
const SLUG = 'lyricrafts';

async function j(res) {
	const t = await res.text();
	if (!res.ok) throw new Error(res.status + ' ' + res.url + ' ' + t);
	return t ? JSON.parse(t) : null;
}

const project = await j(await fetch(`${API}/v2/project/${SLUG}`, {headers: H}));
console.log('project', project.id, project.title, 'status', project.status);

if (cmd === 'body') {
	fs.mkdirSync(path.join(root, 'build'), {recursive: true});
	fs.writeFileSync(path.join(root, 'build', 'modrinth-body-old.md'), project.body);
	console.log('gallery now:', project.gallery.map(g => g.title || g.url).join(' | '));
	const versions = await j(await fetch(`${API}/v2/project/${SLUG}/version`, {headers: H}));
	console.log('versions:', versions.map(v => v.version_number).join(', '));
	process.exit(0);
}

if (cmd === 'gallery-remove') {
	// node tools/modrinth-release.mjs gallery-remove "Title one|Title two"
	const titles = new Set(rest[0].split('|').map(t => t.trim()));
	for (const g of project.gallery.filter(g => titles.has(g.title))) {
		const r = await fetch(`${API}/v2/project/${project.id}/gallery?${new URLSearchParams({url: g.url})}`, {method: 'DELETE', headers: H});
		console.log('removed', g.title, r.status, r.status >= 300 ? await r.text() : '');
	}
	process.exit(0);
}

if (cmd === 'release') {
	const [jar, notesFile, bodyFile, galleryDir] = rest;
	const version = path.basename(jar).match(/(\d+\.\d+\.\d+)/)[1];
	const versions = await j(await fetch(`${API}/v2/project/${SLUG}/version`, {headers: H}));
	if (versions.some(v => v.version_number === version)) {
		console.log(version + ' is already on Modrinth, skipping the upload');
	} else {
		const data = {
			name: 'Lyricraft ' + version,
			version_number: version,
			changelog: fs.readFileSync(notesFile, 'utf8'),
			dependencies: [
				{project_id: 'P7dR8mSH', dependency_type: 'required'}, // Fabric API
				{project_id: 'mOgUt4GM', dependency_type: 'optional'}, // Mod Menu
			],
			game_versions: ['26.3'],
			// MODRINTH_TYPE=beta (or alpha) to put it out as a beta
			version_type: process.env.MODRINTH_TYPE || 'release',
			loaders: ['fabric'],
			featured: !process.env.MODRINTH_TYPE || process.env.MODRINTH_TYPE === 'release',
			project_id: project.id,
			file_parts: ['file'],
			primary_file: 'file',
		};
		const form = new FormData();
		form.append('data', JSON.stringify(data));
		form.append('file', new Blob([fs.readFileSync(jar)], {type: 'application/java-archive'}), path.basename(jar));
		const v = await j(await fetch(`${API}/v2/version`, {method: 'POST', headers: H, body: form}));
		console.log('uploaded version', v.id, v.version_number);
		const env = await fetch(`${API}/v3/version/${v.id}`, {
			method: 'PATCH', headers: {...H, 'Content-Type': 'application/json'}, body: JSON.stringify({environment: 'client_only'}),
		});
		console.log('client only:', env.status);
	}

	const have = new Set(project.gallery.map(g => g.title));
	for (const f of fs.readdirSync(galleryDir).filter(f => f.endsWith('.png')).sort()) {
		// file name: NN_featured?_Title.png
		const m = f.match(/^\d+_(featured_)?(.+)\.png$/);
		const title = m[2].replace(/-/g, ' ');
		if (have.has(title)) {
			console.log('already in gallery:', title);
			continue;
		}
		const q = new URLSearchParams({ext: 'png', featured: m[1] ? 'true' : 'false', title});
		const g = await fetch(`${API}/v2/project/${project.id}/gallery?${q}`, {
			method: 'POST', headers: {...H, 'Content-Type': 'image/png'}, body: fs.readFileSync(path.join(galleryDir, f)),
		});
		console.log('gallery', title, g.status, g.status >= 300 ? await g.text() : '');
	}

	// the page text can show gallery images: {{img:Title}} becomes that image
	const now = await j(await fetch(`${API}/v2/project/${project.id}`, {headers: H}));
	let body = fs.readFileSync(bodyFile, 'utf8');
	body = body.replace(/\{\{img:([^}]+)\}\}/g, (all, title) => {
		const g = now.gallery.find(x => x.title === title.trim());
		if (!g) throw new Error('no gallery image called ' + title);
		return `![${g.title}](${g.url})`;
	});
	const r = await fetch(`${API}/v2/project/${project.id}`, {
		method: 'PATCH', headers: {...H, 'Content-Type': 'application/json'}, body: JSON.stringify({body}),
	});
	console.log('description:', r.status, r.status >= 300 ? await r.text() : '');

}
