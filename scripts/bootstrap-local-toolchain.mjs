// Pinned upstream releases; no elevation, registry writes or security changes.
import {createHash} from 'node:crypto';
import {createReadStream,createWriteStream} from 'node:fs';
import {mkdir,access} from 'node:fs/promises';
import {pipeline} from 'node:stream/promises';
import {Transform} from 'node:stream';
import {spawnSync} from 'node:child_process';
import {spawn} from 'node:child_process';
import {createZstdDecompress,constants} from 'node:zlib';
import path from 'node:path';
const root=path.resolve('.build-tools');await mkdir(root,{recursive:true});
const assets=[
 {name:'xwin.tar.gz',url:'https://github.com/Jake-Shadle/xwin/releases/download/0.10.0/xwin-0.10.0-x86_64-pc-windows-msvc.tar.gz',hash:'96e83665ef5c1406aabd0be603a8d08e67e604f36fda630b6807ee948a614e26',dir:'xwin'},
 {name:'llvm.tar.zst',url:'https://github.com/llvm/llvm-project/releases/download/llvmorg-23.1.6/clang%2Bllvm-23.1.6-x86_64-pc-windows-msvc.tar.zst',hash:'7623f582089983c1cb51030cf1996514b19464e5669099571b399e8543770155',dir:'llvm'},
];
for(const a of assets){const file=path.join(root,a.name);let exists=false;try{await access(file);exists=true;}catch{}
 if(!exists){console.log('Downloading',a.name);const r=await fetch(a.url);if(!r.ok)throw Error(`Download HTTP ${r.status}`);await pipeline(r.body,createWriteStream(file));}
 const hash=createHash('sha256');for await(const chunk of createReadStream(file))hash.update(chunk);if(hash.digest('hex')!==a.hash)throw Error(`Checksum mismatch: ${a.name}`);
 console.log('Verified',a.name);const out=path.join(root,a.dir);await mkdir(out,{recursive:true});
 if(a.name.endsWith('.zst')){
  const tar=spawn('tar.exe',['-xf','-','-C',out,'--strip-components','1'],{stdio:['pipe','inherit','inherit']});
  const done=new Promise((resolve,reject)=>{tar.on('error',reject);tar.on('exit',code=>code===0?resolve():reject(Error(`tar exit ${code}`)));});
  await pipeline(createReadStream(file),createZstdDecompress({params:{[constants.ZSTD_d_windowLogMax]:31}}),tar.stdin);await done;
 }else{const result=spawnSync('tar.exe',['-xf',file,'-C',out,'--strip-components','1'],{stdio:'inherit'});if(result.status!==0)throw Error(`Extraction failed: ${a.name}`);}
}
console.log('LLVM and xwin ready in',root);
