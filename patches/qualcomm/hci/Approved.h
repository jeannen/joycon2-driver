// Read the test host, left and right addresses from three complete lines.
#pragma once
#include "JoyConWake.h"
#include <cstdio>
namespace joycon {
inline bool readAddress(FILE* file, Address& out) {
    char line[20]{};
    if (!fgets(line,sizeof line,file) || strlen(line)!=18 || line[17]!='\n') return false;
    for (int i=0;i<6;++i) {
        if (i && line[i*3-1]!=':') return false;
        unsigned n=0;
        for (int j=0;j<2;++j) {
            char c=line[3*i+j];
            n*=16;
            if (c>='0' && c<='9') n+=c-'0';
            else if (c>='a' && c<='f') n+=c-'a'+10;
            else if (c>='A' && c<='F') n+=c-'A'+10;
            else return false;
        }
        out[5-i]=n;
    }
    return true;
}
inline bool approved(FILE* file, Pair& pair) {
    Pair saved{};
    if (!file || !readAddress(file,saved.host) || !readAddress(file,saved.left.address) ||
        !readAddress(file,saved.right.address) || fgetc(file)!=EOF || ferror(file)) return false;
    if (saved.left.address==saved.right.address || saved.left.address==saved.host ||
        saved.right.address==saved.host) return false;
    pair=saved;
    return true;
}
}
