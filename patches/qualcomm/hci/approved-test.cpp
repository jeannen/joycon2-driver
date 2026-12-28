#include "Approved.h"
#include <cassert>
using namespace joycon;
int main() {
    Pair pair{};
    auto check=[&](const char* text){
        FILE* f=tmpfile();
        assert(f);
        fputs(text,f);
        rewind(f);
        const bool result=approved(f,pair);
        fclose(f);
        return result;
    };
    assert(!approved(nullptr,pair));
    assert(!check(""));
    assert(!check("01:00:03:04:05:06\n02:00:03:04:05:06\n"));
    assert(!check("01:00:03:04:05:06\n02:00:03:04:05:06\n02:00:03:04:05:06\n"));
    assert(!check("01:00:03:04:05:06\n02:00:03:04:05:06\n03:00:03:04:05:0z\n"));
    assert(!check("01:00:03:04:05:06\n02:00:03:04:05:06\n03:00:03:04:05:06\nextra"));
    assert(check("01:00:03:04:05:06\n02:00:03:04:05:0a\n03:00:03:04:05:0B\n"));
    assert(pair.left.address[0]==10 && pair.left.address[5]==2 && pair.right.address[0]==11);
    puts("Passed saved pair parsing, byte order and invalid configuration.");
}
