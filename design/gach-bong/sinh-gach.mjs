// node design/gach-bong/sinh-gach.mjs
// Sinh tệp gạch: một viên (xoay được) và một khối 2x2 để lặp làm nền
import fs from 'node:fs';
const C={w:'#fff',sky:'#cdebf9',blue:'#0a78be',jade:'#1fae93',mint:'#c9f0e4',sun:'#ffc53d'};
const leaf=(x,y,l,w,r,f)=>`<path transform="translate(${x} ${y}) rotate(${r})" d="M0 0Q${+(l*.45).toFixed(1)} ${-w} ${l} 0Q${+(l*.45).toFixed(1)} ${w} 0 0z" fill="${f}"/>`;
const A=`<path d="M0 0H100V100H0z" fill="${C.w}"/><path d="M0 0H62A62 62 0 0 1 0 62z" fill="${C.sky}"/><path d="M0 0H50A50 50 0 0 1 0 50z" fill="${C.w}"/><g transform="translate(27 27) rotate(45)"><path d="M0-8.500H14.500a8.500 8.500 0 0 1 0 17H0z" fill="${C.blue}"/><path d="M0-8.500H-14.500a8.500 8.500 0 0 0 0 17H0z" fill="${C.jade}"/></g><path d="M0 0H13A13 13 0 0 1 0 13z" fill="${C.sun}"/><path d="M100 60V100H60V88H88V60z" fill="${C.blue}"/>${leaf(84,84,34,11,225,C.jade)}<circle cx="82" cy="18" r="5" fill="${C.sun}"/><circle cx="18" cy="82" r="5" fill="${C.sun}"/>${leaf(100,0,26,8,135,C.mint)}${leaf(0,100,26,8,-45,C.mint)}`;
const one=`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">${A}</svg>`;
const four=`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 200" width="200" height="200"><defs><g id="a">${A}</g></defs>${[[0,0,180],[100,0,270],[0,100,90],[100,100,0]].map(([x,y,r])=>`<use href="#a" transform="translate(${x} ${y}) rotate(${r} 50 50)"/>`).join('')}</svg>`;
const O=new URL('../../web/public/pattern/',import.meta.url);fs.writeFileSync(new URL('vien.svg',O),one);fs.writeFileSync(new URL('bong.svg',O),four);console.log(one.length,four.length);
